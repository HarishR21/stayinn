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

    public UUID complete(String token, String next) {
        byte[] hash = digest(token);
        AuthFailure invalid = new AuthFailure(400,"RESET_INVALID");
        // Lock the account first, then recheck the token under lock after any concurrent rotation.
        record Result(UUID id, AuthFailure failure) {}
        Result result = tx.execute(status -> {
            UUID id = db.sql("""
                select a.id from account a join password_reset r on r.account_id=a.id
                where r.token_hash=? and a.status<>'DEACTIVATED' for update of a
                """).param(hash).query(UUID.class).optional().orElse(null);
            if (id == null || !db.sql("""
                select account_id from password_reset where account_id=? and token_hash=?
                and expires_at>? for update
                """).params(id,hash,Timestamp.from(clock.instant())).query(UUID.class).optional().isPresent()) {
                history.audit(id,"PASSWORD_RESET","FAILURE");
                return new Result(id,invalid);
            }
            return new Result(id,passwords.replace(id,passwords.lockAccount(id),next,"PASSWORD_RESET"));
        });
        if (result.failure()!=null) throw result.failure();
        return result.id();
    }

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
