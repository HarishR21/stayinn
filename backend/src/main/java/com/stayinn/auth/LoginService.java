package com.stayinn.auth;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class LoginService {
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final PasswordEncoder passwords;
    private final AuthHistory history;
    private String dummyHash;

    @jakarta.annotation.PostConstruct
    void initialize() {
        dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    record Credentials(SessionService.Identity user, String hash, boolean verified) {
        @Override public String toString() { return "Credentials[redacted]"; }
    }

    private Optional<Credentials> account(String email) {
        return db.sql("""
            select id, role, status, password_hash, verified_at is not null
            from account where email=? for update
            """).param(email).query((rs,i) -> new Credentials(new SessionService.Identity(
                rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3)),rs.getString(4),rs.getBoolean(5))).optional();
    }

    private UUID requireSuccess(UUID result) {
        if (result == null) throw new AuthFailure(401,"LOGIN_FAILED");
        return result;
    }

    public UUID password(String email, String password, String ip) {
        return requireSuccess(tx.execute(status -> {
            var credentials = account(email);
            boolean matches = passwords.matches(password, credentials.map(Credentials::hash).orElse(dummyHash));
            if (matches && credentials.filter(c -> c.verified() && c.user().allowed()).isPresent())
                return credentials.get().user().id();
            history.audit(credentials.map(c -> c.user().id()).orElse(null),"PASSWORD_LOGIN","FAILURE");
            return null;
        }));
    }
}
