package kr.bomcafe.order;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Statement;
import java.util.*;
import kr.bomcafe.menu.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/**
 * 봄카페 v2의 견적, 요청 번호 재사용 검사와 주문 시점 단가 보관을 담당한다.
 * 메뉴 행을 코드 순서로 잠가 가격 변경과 주문 접수의 순서를 결정한다.
 */
@Service
public class OrderService {
    private final JdbcTemplate jdbc;
    private final MenuService menus;
    public OrderService(JdbcTemplate jdbc, MenuService menus) { this.jdbc=jdbc; this.menus=menus; }

    public record Item(String menuId, Object quantity, String temperature, Object shots,
                       String whip, Object expectedPrice) {}
    public record Request(String requestId, String serviceType, List<Item> items, Object expectedTotal) {}
    public record Line(String menuId, String name, int quantity, String temperature, int shots,
                       String whip, int unitPrice, int optionPrice, int subtotal) {}
    public record Quote(List<Line> items, int total) {}
    public record Receipt(long orderId, int total, boolean reused) {}
    public record Header(long orderId, int total, String serviceType, String createdAt) {}

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(BAD_REQUEST,message);
    }
    private static ResponseStatusException changed(String message) {
        return new ResponseStatusException(CONFLICT,message);
    }

    /** UC-03 견적은 주문번호를 발급하거나 자료를 저장하지 않는다. */
    public Quote quote(Request request) { return calculate(request,false); }

    private void check(Request r) {
        if (!"takeaway".equals(r.serviceType()) && !"dine_in".equals(r.serviceType()))
            throw bad("매장 또는 포장을 선택해 주세요.");
        if (r.items()==null || r.items().isEmpty() || r.items().size()>100)
            throw bad("메뉴를 1~100개 항목으로 담아 주세요.");
        for (Item item:r.items()) {
            if (item==null || item.menuId()==null || !item.menuId().matches("[a-z0-9_]{1,64}")
                    || !(item.quantity() instanceof Integer n) || n<1 || n>99
                    || !(item.shots() instanceof Integer s) || s<0 || s>3
                    || item.whip()==null || !Set.of("normal","none","extra").contains(item.whip())
                    || item.temperature()==null || !Set.of("","hot","ice").contains(item.temperature())
                    || !(item.expectedPrice() instanceof Integer price) || price<1)
                throw bad("수량, 온도, 옵션과 단가를 확인해 주세요.");
        }
    }

    private Quote calculate(Request r,boolean lock) {
        check(r);
        Map<String,Menu> catalog = new TreeMap<>();
        r.items().stream().map(Item::menuId).distinct().sorted()
                .forEach(k -> catalog.put(k,menus.find(k,lock)));
        var fees=menus.fees();
        List<Line> lines=new ArrayList<>();
        long total=0;
        for (Item item:r.items()) {
            Menu m=catalog.get(item.menuId());
            if (!m.menuId().equals(item.menuId())) throw bad("메뉴 코드를 확인해 주세요.");
            if (m.soldOut()) throw changed(m.name()+" 메뉴가 품절됐어요. 장바구니를 확인해 주세요.");
            if (!item.expectedPrice().equals(m.price())) throw changed(m.name()+" 가격이 변경됐어요. 금액을 다시 확인해 주세요.");
            if (m.temperatures().isEmpty() ? !item.temperature().isEmpty() : !m.temperatures().contains(item.temperature()))
                throw bad(m.name()+" 온도를 확인해 주세요.");
            int shots=(Integer)item.shots(), n=(Integer)item.quantity();
            if ((shots>0 && !m.allowShot()) || (!"normal".equals(item.whip()) && !m.allowWhip()))
                throw bad("이 메뉴에는 선택한 옵션을 적용할 수 없습니다.");
            int extra=shots*fees.get("extra_shot")+("extra".equals(item.whip()) ? fees.get("whipped_cream") : 0);
            int unit=m.price()+extra;
            total += (long)unit*n;
            if (total>Integer.MAX_VALUE) throw bad("한 번에 주문할 수 있는 금액을 넘었습니다.");
            lines.add(new Line(m.menuId(),m.name(),n,item.temperature(),shots,item.whip(),unit,extra,unit*n));
        }
        return new Quote(lines,(int)total);
    }

    private String fingerprint(Request request) {
        // 필드 문자 집합과 수치 타입을 check()에서 제한한 뒤 동일 요청인지 비교한다.
        String value=request.serviceType()+"|"+request.items()+"|"+request.expectedTotal();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private Receipt previous(String key,String hash) {
        var rows=jdbc.query("SELECT order_id,total_price,request_hash FROM cafe_orders WHERE request_id=?",
                (r,i)->{
                    if (!hash.equals(r.getString(3))) throw changed("같은 요청 번호에 다른 주문을 저장할 수 없습니다.");
                    return new Receipt(r.getLong(1),r.getInt(2),true);
                },key);
        return rows.isEmpty()?null:rows.getFirst();
    }

    /**
     * UC-03 요청 번호를 확인한 후 품목과 합계를 한 트랜잭션으로 저장한다.
     * @param request 화면에서 최종 확인한 주문
     * @return 신규 또는 재전송 주문의 번호와 총금액
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Receipt place(Request request) {
        check(request);
        if (request.requestId()==null || !request.requestId().matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
                || !(request.expectedTotal() instanceof Integer expected) || expected<1)
            throw bad("요청 번호와 확인 금액이 필요합니다.");
        String key=request.requestId(), hash=fingerprint(request);
        Receipt old=previous(key,hash);
        if (old!=null) return old;
        Quote q=calculate(request,true);
        if (q.total()!=expected) throw changed("주문 금액을 다시 확인해 주세요.");
        GeneratedKeyHolder holder=new GeneratedKeyHolder();
        try {
            jdbc.update(c -> {
                var ps=c.prepareStatement("""
                    INSERT INTO cafe_orders(request_id,request_hash,service_type,total_price)
                    VALUES(?,?,?,?)
                    """,Statement.RETURN_GENERATED_KEYS);
                ps.setString(1,key); ps.setString(2,hash);
                ps.setString(3,request.serviceType()); ps.setInt(4,q.total()); return ps;
            },holder);
        } catch (DuplicateKeyException e) {
            Receipt concurrent=previous(key,hash);
            if (concurrent!=null) return concurrent;
            throw e;
        }
        long id=((Number)holder.getKeyList().getFirst().values().iterator().next()).longValue();
        int index=0;
        for (var l:q.items()) jdbc.update("""
            INSERT INTO cafe_order_items(order_id,line_no,menu_id,menu_name,unit_price,quantity,
                temperature,extra_shots,whipped_cream,option_unit_price) VALUES(?,?,?,?,?,?,?,?,?,?)
            """,id,++index,l.menuId(),l.name(),l.unitPrice(),l.quantity(),l.temperature(),l.shots(),l.whip(),l.optionPrice());
        return new Receipt(id,q.total(),false);
    }

    private static final RowMapper<Header> HEADER=(r,i)->new Header(r.getLong(1),r.getInt(2),r.getString(3),
            r.getTimestamp(4).toLocalDateTime().toString().replace('T',' '));
    private static final String HEAD="SELECT order_id,total_price,service_type,created_at FROM cafe_orders ";

    /** UC-04 최근 주문. */
    public List<Header> recent() { return jdbc.query(HEAD+"ORDER BY order_id DESC LIMIT 100",HEADER); }

    /** UC-04 현재 메뉴 가격이 아니라 접수 당시 단가를 읽는다. */
    public Map<String,Object> detail(long id) {
        var headers=jdbc.query(HEAD+"WHERE order_id=?",HEADER,id);
        if (headers.isEmpty()) throw new ResponseStatusException(NOT_FOUND,"해당 주문번호가 없습니다.");
        var lines=jdbc.query("""
            SELECT menu_id,menu_name,quantity,temperature,extra_shots,whipped_cream,unit_price,option_unit_price
            FROM cafe_order_items WHERE order_id=? ORDER BY line_no
            """,(r,i)->new Line(r.getString(1),r.getString(2),r.getInt(3),r.getString(4),
            r.getInt(5),r.getString(6),r.getInt(7),r.getInt(8),r.getInt(7)*r.getInt(3)),id);
        return Map.of("order",headers.getFirst(),"items",lines);
    }
}
