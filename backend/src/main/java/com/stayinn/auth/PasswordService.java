package com.stayinn.auth;

import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class PasswordService {
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final PasswordEncoder passwords;
    private final SessionService sessions;
    private final AuthLimits limits;
    private final AuthHistory history;

    String lockAccount(UUID id) {
        return db.sql("select password_hash from account where id=? and status<>'DEACTIVATED' for update")
            .param(id).query(String.class).optional().orElseThrow(() -> new AuthFailure(403,"ACCESS_DENIED"));
    }

    AuthFailure replace(UUID id, String hash, String next, String action) {
        if (passwords.matches(next,hash)) {
            history.audit(id,action,"FAILURE");
            return new AuthFailure(400,"PASSWORD_REUSED");
        }
        db.sql("update account set password_hash=?, credential_version=credential_version+1 where id=?")
            .params(passwords.encode(next),id).update();
        sessions.revokeAll(id);
        history.audit(id,action,"SUCCESS");
        return null;
    }

    public void change(Authentication auth, HttpSession session, String ip, String current, String next) {
        sessions.current(session,auth);
        UUID id = UUID.fromString(auth.getName());
        AuthFailure failure = tx.execute(status -> {
            String email = db.sql("select email from account where id=?").param(id).query(String.class).single();
            limits.check(ip,email);
            String hash = lockAccount(id);
            if (!sessions.current(session,auth).status().equals("ACTIVE")) throw new AuthFailure(403,"ACCESS_DENIED");
            if (!passwords.matches(current,hash)) {
                limits.failed(ip,email);
                history.audit(id,"PASSWORD_CHANGE","FAILURE");
                return new AuthFailure(400,"CURRENT_PASSWORD_INVALID");
            }
            return replace(id,hash,next,"PASSWORD_CHANGE");
        });
        if (failure != null) throw failure;
    }
}
