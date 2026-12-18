package kr.bomcafe.menu;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** 손님과 관리자의 공통 메뉴 조회, 관리자 전용 변경 API. */
@RestController
public class MenuController {
    private final MenuService menus;
    public MenuController(MenuService menus) { this.menus = menus; }

    /** 가격과 옵션을 내려준다. */
    @GetMapping("/api/menu-options")
    public Map<String,Object> catalog() {
        return Map.of("menus",menus.list(),"fees",menus.fees());
    }

    /** UC-02 가격 및 판매 상태를 함께 반영한다. */
    @PutMapping("/api/admin/menus/{id}")
    public Menu update(@PathVariable String id, @RequestBody MenuService.Change change) {
        return menus.update(id,change);
    }
}
