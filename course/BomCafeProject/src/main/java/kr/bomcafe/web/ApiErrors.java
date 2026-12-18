package kr.bomcafe.web;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 화면에서 사용할 요청 오류만 반환한다. DB 내부 오류나 계정 정보는 노출하지 않는다. */
@RestControllerAdvice
public class ApiErrors {
    /** 명시적으로 거절한 요청의 상태 코드와 안내를 전달한다. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> handle(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
                .body(Map.of("error", e.getReason() == null ? "요청을 확인해 주세요." : e.getReason()));
    }

    /** 형식이 잘못된 JSON을 처리한다. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String,String>> malformed() {
        return ResponseEntity.badRequest().body(Map.of("error","입력 형식을 확인해 주세요."));
    }
}
