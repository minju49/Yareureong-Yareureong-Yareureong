package kr.bomcafe;

import org.springframework.boot.SpringApplication;

/** GitHub 소스에서 화면을 확인할 때만 쓰는 실행점. 종료 시 모든 변경사항을 버린다. */
public final class Preview {
    private Preview() {}

    public static void main(String[] args) {
        SpringApplication.run(BomCafeApplication.class,
                "--spring.datasource.url=jdbc:h2:mem:preview;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "--spring.datasource.username=sa", "--spring.datasource.password=");
    }
}
