package kr.bomcafe;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 두 실행 방식에서 같은 HTTP 요청을 보낸다.
 * Maven은 메모리 DB를 만들고 제출용 실행기는 빈 MariaDB를 기동한다.
 * 데이터가 이어지는 가격 변경 및 품절 시나리오는 번호순으로 검증한다.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class BomCafeTest {
    static String url;
    static AutoCloseable server;
    static HttpClient admin, guest;
    static String firstOrder;
    static long firstId;

    static HttpClient client() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL))
                .connectTimeout(Duration.ofSeconds(5)).build();
    }
    @BeforeAll static void start() throws Exception {
        String port=System.getenv("BOM_TEST_PORT");
        if(port==null) {
            server=TestServer.boot();
            port=System.getProperty("bom.test.port");
        }
        url="http://127.0.0.1:"+Integer.parseInt(port)+"/api/";
        admin=client(); guest=client();
    }
    @AfterAll static void stop() throws Exception {
        if(admin!=null)admin.close();
        if(guest!=null)guest.close();
        if(server!=null)server.close();
    }

    static String send(HttpClient client,String method,String path,String body,int status) throws Exception {
        var req=HttpRequest.newBuilder(URI.create(url+path)).timeout(Duration.ofSeconds(12))
                .header("Content-Type","application/json").header("X-Bom-Request","kiosk")
                .method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build();
        var r=client.send(req,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(status,r.statusCode(),()->method+" "+path+" "+r.body());
        return r.body();
    }
    static String get(String path,int status) throws Exception { return send(admin,"GET",path,null,status); }
    static String menu(int price,boolean sold,int rev){
        return "{\"price\":"+price+",\"soldOut\":"+sold+",\"revision\":"+rev+"}";
    }
    static String change(int price,boolean sold,int rev,int status) throws Exception {
        return send(admin,"PUT","admin/menus/americano",menu(price,sold,rev),status);
    }
    static String order(int price,int n,int shots,int total) {
        return """
          {"requestId":"%s","serviceType":"takeaway","expectedTotal":%d,"items":[
           {"menuId":"americano","quantity":%d,"temperature":"ice","shots":%d,"whip":"normal","expectedPrice":%d}]}
          """.formatted(UUID.randomUUID(),total,n,shots,price);
    }
    static String buy(String json,int status) throws Exception { return send(guest,"POST","orders",json,status); }
    static long number(String json,String field) {
        Matcher m=Pattern.compile("\""+field+"\":(\\d+)").matcher(json);
        assertTrue(m.find(),json);return Long.parseLong(m.group(1));
    }
    static String credentials(String pass){return "{\"id\":\"admin\",\"password\":\""+pass+"\"}";}

    @Test @Order(1) void T01_guestMenu() throws Exception {
        String data=send(guest,"GET","menu-options",null,200);
        assertEquals(61,data.split("\"menuId\"").length-1);
        assertTrue(data.contains("아메리카노"));assertTrue(data.contains("\"price\":1800"));
    }
    @Test @Order(2) void T02_protectedEndpoints() throws Exception {
        change(2200,true,0,401); get("admin/orders",401);get("admin/orders/1",401);
    }
    @Test @Order(3) void T03_blankCredentials() throws Exception {
        send(admin,"POST","login",credentials(""),400);get("admin/session",401);
    }
    @Test @Order(4) void T04_wrongPassword() throws Exception {
        send(admin,"POST","login",credentials("wrong"),401);get("admin/session",401);
    }
    @Test @Order(5) void T05_login() throws Exception {
        send(admin,"POST","login",credentials("Bom2026!"),200);
        assertTrue(get("admin/session",200).contains("admin"));
        send(guest,"GET","admin/session",null,401);
    }
    @Test @Order(6) void T06_priceBounds() throws Exception {
        change(0,false,0,400); change(-1,false,0,400); change(1000001,false,0,400);
        send(admin,"PUT","admin/menus/americano",menu(1,false,0).replace(":1,",":1.5,"),400);
    }
    @Test @Order(7) void T07_unknownMenu() throws Exception {
        send(admin,"PUT","admin/menus/not_found",menu(1000,false,0),404);
        buy(order(1800,1,0,1800).replace("americano","not_found"),404);
    }
    @Test @Order(8) void T08_quoteOnly() throws Exception {
        String q=send(guest,"POST","orders/quote",order(1800,2,1,4600),200);
        assertEquals(4600,number(q,"total"));assertEquals("[]",get("admin/orders",200));
    }
    @Test @Order(9) void T09_invalidOptions() throws Exception {
        buy(order(1800,0,0,1800),400);buy(order(1800,1,4,3800),400);
        buy(order(1800,1,0,1800).replace("\"ice\"","\"warm\""),400);
        buy(order(3800,1,1,4300).replace("americano","mango_smoothie"),400);
        assertEquals("[]",get("admin/orders",200));
    }
    @Test @Order(10) void T10_wrongTotal() throws Exception {
        buy(order(1800,2,1,3600),409);assertEquals("[]",get("admin/orders",200));
    }
    @Test @Order(11) void T11_storeOrder() throws Exception {
        firstOrder=order(1800,2,1,4600);
        String result=buy(firstOrder,201);firstId=number(result,"orderId");
        assertEquals(4600,number(result,"total"));assertTrue(firstId>0);
    }
    @Test @Order(12) void T12_repeatAndConflict() throws Exception {
        String r=buy(firstOrder,200);
        assertEquals(firstId,number(r,"orderId"));assertTrue(r.contains("\"reused\":true"));
        buy(firstOrder.replace("takeaway","dine_in"),409);
        assertEquals(1,get("admin/orders",200).split("\"orderId\"").length-1);
    }
    @Test @Order(13) void T13_changePrice() throws Exception {
        assertEquals(1,number(change(2100,false,0,200),"revision"));
        String data=send(guest,"GET","menu-options",null,200);
        assertTrue(data.contains("\"price\":2100"));
    }
    @Test @Order(14) void T14_revisionConflict() throws Exception {
        change(2300,true,0,409);
        assertEquals(2100,number(send(guest,"POST","orders/quote",order(2100,1,0,2100),200),"total"));
    }
    @Test @Order(15) void T15_recheckCart() throws Exception {
        buy(order(1800,1,0,1800),409);
        assertEquals(1,get("admin/orders",200).split("\"orderId\"").length-1);
    }
    @Test @Order(16) void T16_soldOut() throws Exception {
        assertTrue(change(2100,true,1,200).contains("\"soldOut\":true"));
        buy(order(2100,1,0,2100),409);send(guest,"POST","orders/quote",order(2100,1,0,2100),409);
    }
    @Test @Order(17) void T17_historicalPrice() throws Exception {
        String result=get("admin/orders/"+firstId,200);
        assertEquals(4600,number(result,"total"));assertEquals(2300,number(result,"unitPrice"));
        assertEquals(1,number(result,"shots"));assertEquals(2,number(result,"quantity"));
        get("admin/orders/99999999",404);
    }
    @Test @Order(18) void T18_resumeAndWhip() throws Exception {
        change(2100,false,2,200);
        assertEquals(2600,number(buy(order(2100,1,0,2600).replace("normal","extra"),201),"total"));
    }
    @Test @Order(19) void T19_doubleClick() throws Exception {
        String same=order(2100,1,0,2100);
        try(var pool=Executors.newFixedThreadPool(2)){
            Callable<String> task=()->{
                var req=HttpRequest.newBuilder(URI.create(url+"orders"))
                        .header("Content-Type","application/json").header("X-Bom-Request","kiosk")
                        .timeout(Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.ofString(same)).build();
                var r=guest.send(req,HttpResponse.BodyHandlers.ofString());
                assertTrue(r.statusCode()==201||r.statusCode()==200,r.body());return r.body();
            };
            var a=pool.submit(task);var b=pool.submit(task);
            assertEquals(number(a.get(),"orderId"),number(b.get(),"orderId"));
            assertEquals(3,get("admin/orders",200).split("\"orderId\"").length-1);
        }
    }
    @Test @Order(20) void T20_logout() throws Exception {
        send(admin,"POST","admin/logout","{}",200);
        get("admin/session",401);change(1800,false,3,401);get("admin/orders",401);
    }
}
