package kr.bomcafe.admin;

import java.util.Map;
import jakarta.servlet.http.*;
import kr.bomcafe.web.AdminGuard;
import org.springframework.web.bind.annotation.*;

/** UC-01 관리자 로그인, UC-05 로그아웃을 담당한다. */
@RestController
public class AdminController {
    private final AuthService auth;
    public AdminController(AuthService auth) { this.auth = auth; }
    public record Credentials(String id, String password) {}

    /** 이전 세션을 만료시키고 검증 성공 시에만 새 세션을 발급한다. */
    @PostMapping("/api/login")
    public Map<String,String> login(@RequestBody Credentials form, HttpServletRequest request) {
        var old = request.getSession(false);
        if (old != null) old.invalidate();
        String id = auth.authenticate(form.id(),form.password());
        request.getSession(true).setAttribute(AdminGuard.KEY,id);
        return Map.of("id",id);
    }

    /** 새로고침 시 관리자 로그인 상태를 확인한다. */
    @GetMapping("/api/admin/session")
    public Map<String,String> session(HttpSession session) {
        return Map.of("id",(String)session.getAttribute(AdminGuard.KEY));
    }

    /** 서버의 세션을 폐기한다. */
    @PostMapping("/api/admin/logout")
    public Map<String,Boolean> logout(HttpSession session) {
        session.invalidate();
        return Map.of("ok",true);
    }
}
