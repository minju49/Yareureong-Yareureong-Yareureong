package kr.bomcafe.menu;

import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/** 메뉴판과 관리자 화면에서 같은 카탈로그를 사용한다. */
@Service
public class MenuService {
    private final JdbcTemplate jdbc;
    public MenuService(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    private static final String SELECT = """
        SELECT m.menu_id,m.name,m.category,m.price,m.sold_out,m.revision,m.temperatures,
               p.allow_shot,p.allow_whip,p.default_whipped
        FROM menus_catalog m LEFT JOIN cafe_menu_options p ON p.menu_id=m.menu_id
        """;
    private static final RowMapper<Menu> ROW = (r,i) -> new Menu(
            r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getBoolean(5),r.getInt(6),
            r.getString(7).isEmpty() ? List.of() : List.of(r.getString(7).split(",")),
            r.getBoolean(8),r.getBoolean(9),r.getBoolean(10));

    /** 품절 상품을 포함하여 표시 순서대로 메뉴를 조회한다. */
    public List<Menu> list() { return jdbc.query(SELECT+" ORDER BY m.id",ROW); }

    /** 옵션 요금은 메뉴 기본가와 분리하여 DB에서 읽는다. */
    public Map<String,Integer> fees() {
        Map<String,Integer> result = new LinkedHashMap<>();
        jdbc.query("SELECT option_id,price FROM cafe_option_catalog",
                (RowCallbackHandler)rs -> result.put(rs.getString(1),rs.getInt(2)));
        return result;
    }

    /** 주문 처리 중에는 수정과 엇갈리지 않도록 해당 메뉴를 잠근다. */
    public Menu find(String id, boolean lock) {
        var found = jdbc.query(SELECT+" WHERE m.menu_id=?"+(lock?" FOR UPDATE":""),ROW,id);
        if (found.isEmpty()) throw new ResponseStatusException(NOT_FOUND,"등록되지 않은 메뉴입니다.");
        return found.getFirst();
    }

    /**
     * 관리자 두 명이 같은 메뉴를 열었으면 먼저 저장한 변경을 보존한다.
     * @param id 메뉴 코드
     * @param change 변경할 가격, 품절 여부, 조회 당시의 차수
     * @return 변경된 메뉴
     */
    @Transactional
    public Menu update(String id, Change change) {
        if (!(change.price() instanceof Integer price) || price<1 || price>1_000_000
                || !(change.soldOut() instanceof Boolean sold)
                || !(change.revision() instanceof Integer rev) || rev<0)
            throw new ResponseStatusException(BAD_REQUEST,"가격은 1원부터 100만원까지 정수로 입력해 주세요. 판매 상태도 확인해 주세요.");
        int count = jdbc.update("""
            UPDATE menus_catalog SET price=?, sold_out=?, revision=revision+1
            WHERE menu_id=? AND revision=?
            """,price,sold,id,rev);
        Menu latest = find(id,false);
        if (count==0) throw new ResponseStatusException(CONFLICT,"다른 화면에서 변경했습니다. 새로 조회한 뒤 다시 저장해 주세요.");
        return latest;
    }

    /** 소수 가격 등이 자동 변환되지 않도록 JSON 값의 실제 타입을 검사한다. */
    public record Change(Object price, Object soldOut, Object revision) {}
}
