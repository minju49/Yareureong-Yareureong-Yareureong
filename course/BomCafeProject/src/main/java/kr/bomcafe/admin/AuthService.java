package kr.bomcafe.admin;

import java.security.*;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/** 실습용 관리자 계정을 최초 한 번 생성하고 비밀번호를 검증한다. */
@Service
public class AuthService implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    public AuthService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public void run(ApplicationArguments args) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM cafe_admin", Integer.class) != 0) return;
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String initial = System.getenv().getOrDefault("BOM_ADMIN_PASSWORD", "Bom2026!");
        jdbc.update("INSERT INTO cafe_admin(login_id,salt,pass_hash) VALUES (?,?,?)",
                "admin", HexFormat.of().formatHex(salt), HexFormat.of().formatHex(derive(initial,salt)));
    }

    private byte[] derive(String text, byte[] salt) {
        PBEKeySpec key = new PBEKeySpec(text.toCharArray(),salt,600_000,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(key).getEncoded(); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
        finally { key.clearPassword(); }
    }

    /**
     * 아이디로 조회한 계정의 해시와 입력값의 해시를 비교한다.
     * @param id 로그인 아이디
     * @param password 입력한 비밀번호
     * @return 검증한 계정의 아이디
     */
    public String authenticate(String id, String password) {
        if (id == null || id.isBlank() || password == null || password.isBlank()
                || id.length() > 40 || password.length() > 128)
            throw new ResponseStatusException(BAD_REQUEST,"아이디와 비밀번호를 입력해 주세요.");
        var users = jdbc.queryForList("SELECT login_id,salt,pass_hash FROM cafe_admin WHERE login_id=?",id.trim());
        byte[] salt = users.isEmpty() ? new byte[16] : HexFormat.of().parseHex((String)users.getFirst().get("salt"));
        byte[] actual = derive(password,salt);
        if (users.isEmpty() || !MessageDigest.isEqual(actual,
                HexFormat.of().parseHex((String)users.getFirst().get("pass_hash"))))
            throw new ResponseStatusException(UNAUTHORIZED,"아이디 또는 비밀번호가 맞지 않습니다.");
        return (String)users.getFirst().get("login_id");
    }
}
