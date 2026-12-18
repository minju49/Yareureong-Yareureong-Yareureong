package kr.bomcafe.order;

import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 견적과 확정 주문을 구분하고 주문 목록과 상세는 관리자에게만 제공한다. */
@RestController
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders = orders; }

    /** 장바구니의 품절 여부와 현재 가격을 검증한다. */
    @PostMapping("/api/orders/quote")
    public OrderService.Quote quote(@RequestBody OrderService.Request req) {
        return orders.quote(req);
    }

    /** 첫 저장은 201, 같은 요청의 재시도는 기존 번호와 200을 반환한다. */
    @PostMapping("/api/orders")
    public ResponseEntity<OrderService.Receipt> create(@RequestBody OrderService.Request req) {
        var result = orders.place(req);
        return ResponseEntity.status(result.reused() ? 200 : 201).body(result);
    }

    /** 최근 100개 주문을 번호 역순으로 조회한다. */
    @GetMapping("/api/admin/orders")
    public List<OrderService.Header> recent() { return orders.recent(); }

    /** 한 건의 저장 시점 가격과 온도, 옵션을 확인한다. */
    @GetMapping("/api/admin/orders/{id}")
    public Map<String,Object> detail(@PathVariable long id) { return orders.detail(id); }
}
