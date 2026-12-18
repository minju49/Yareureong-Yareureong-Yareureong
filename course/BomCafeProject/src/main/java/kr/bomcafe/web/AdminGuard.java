package kr.bomcafe.web;

import jakarta.servlet.http.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/** 보호된 API에서 매 요청마다 관리자 세션을 검사한다. */
@Configuration
public class AdminGuard implements WebMvcConfigurer, HandlerInterceptor {
    public static final String KEY = "bom.admin";

    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    /** 세션 발급 전의 로그인과 손님용 조회 및 주문만 공개한다. */
    @Override public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        res.setHeader("Cache-Control", "no-store");
        String path = req.getRequestURI();
        String method = req.getMethod();
        if (!method.equals("GET") && !method.equals("HEAD")) {
            // 다른 사이트의 일반 폼 요청에는 이 헤더가 없고 교차 출처 요청은 허용하지 않는다.
            if (!"kiosk".equals(req.getHeader("X-Bom-Request")))
                throw new ResponseStatusException(FORBIDDEN,"이 화면을 새로 열어 주세요.");
        }
        boolean open = (method.equals("POST") && (path.equals("/api/login") || path.equals("/api/orders")
                         || path.equals("/api/orders/quote")))
                || (method.equals("GET") && path.equals("/api/menu-options"));
        if (!open) {
            HttpSession session = req.getSession(false);
            if (session == null || session.getAttribute(KEY) == null)
                throw new ResponseStatusException(UNAUTHORIZED,"관리자 로그인이 필요합니다.");
        }
        return true;
    }
}
