package com.stayinn.auth;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class ResetService {
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final AuthLimits limits;
    private final AuthHistory history;
    private final Clock clock;
    private final PasswordService passwords;
    private final ResetMail delivery;
    private final SecureRandom random = new SecureRandom();

    private byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    public void request(String email, String ip) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        byte[] hash = digest(token);
        UUID id = tx.execute(status -> {
            var now = limits.reserveSend(ip,email,"RESET_SEND");
            var account = db.sql("select id from account where email=? and status<>'DEACTIVATED' for update")
                .param(email).query(UUID.class).optional();
            history.audit(account.orElse(null),"RESET_REQUEST","ACCEPTED");
            if (account.isEmpty()) return null;
            db.sql("""
                insert into password_reset(account_id,token_hash,expires_at) values (?,?,?)
                on conflict(account_id) do update set token_hash=excluded.token_hash, expires_at=excluded.expires_at
                """).params(account.get(),hash,Timestamp.from(now.plusSeconds(900))).update();
            return account.get();
        });
        if (id != null) delivery.send(id,email,token,hash);
    }
}
