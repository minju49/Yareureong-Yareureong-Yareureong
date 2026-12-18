package kr.bomcafe;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 관리자 화면과 고객 키오스크를 한 포트에서 제공하는 진입점. */
@SpringBootApplication
public class BomCafeApplication {
    /** Spring Boot 내장 서버를 실행한다. */
    public static void main(String[] args) {
        SpringApplication.run(BomCafeApplication.class, args);
    }
}
