package kr.bomcafe;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Maven 단독 시험에 사용하는 격리 서버. 수업용 실행기의 MariaDB와 분리한다. */
final class TestServer {
    static AutoCloseable boot() {
        ConfigurableApplicationContext ctx=SpringApplication.run(BomCafeApplication.class,
            "--server.port=0",
            "--spring.datasource.url=jdbc:h2:mem:bomtest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "--spring.datasource.username=sa","--spring.datasource.password=");
        System.setProperty("bom.test.port",ctx.getEnvironment().getRequiredProperty("local.server.port"));
        return ctx;
    }
}
