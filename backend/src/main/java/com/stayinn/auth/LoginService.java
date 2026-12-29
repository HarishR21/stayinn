package com.stayinn.auth;

import java.util.*;
import java.time.*;
import java.sql.Timestamp;
import java.security.MessageDigest;
import org.springframework.mail.MailException;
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
    private final Clock clock;
    private final OtpCodes codes;
    private final AuthLimits limits;
    private String dummyHash;

    public record LoginChallenge(UUID challengeId, Instant expiresAt, Instant resendAt) {}

    public LoginChallenge send(String email, String ip) {
        UUID id = UUID.randomUUID();
        String code = codes.generate();
        record Delivery(UUID recipient, LoginChallenge challenge) {}
        Delivery delivery = tx.execute(status -> {
            Instant now = limits.reserveSend(ip,email,"LOGIN_SEND");
            Instant end = now.plusSeconds(300);
            var user = account(email).map(Credentials::user).filter(SessionService.Identity::allowed);
            UUID target = user.map(SessionService.Identity::id).orElse(null);
            // Unknown addresses receive the same response shape and cooldown.
            db.sql("""
                insert into login_challenge(id,email,account_id,code_hash,expires_at) values (?,?,?,?,?)
                on conflict(email) do update set id=excluded.id,account_id=excluded.account_id,
                    code_hash=excluded.code_hash,expires_at=excluded.expires_at,failures=0
                """).params(id,email,target,codes.digest(id,code),Timestamp.from(end)).update();
            return new Delivery(target,new LoginChallenge(id,end,now.plusSeconds(60)));
        });
        if (delivery.recipient() != null) {
            try {
                codes.send(email,code,"Your StayInn sign-in code");
            } catch (MailException ex) {
                db.sql("delete from login_challenge where id=?").param(id).update();
                history.audit(delivery.recipient(),"OTP_DELIVERY","FAILURE");
                throw new AuthFailure(503,"DELIVERY_FAILED");
            }
        }
        return delivery.challenge();
    }

    public SessionService.Grant verify(UUID id, String code, String ip) {
        var result = tx.execute(status -> {
            String email = db.sql("select email from login_challenge where id=?").param(id)
                .query(String.class).optional().orElse(null);
            limits.check(ip,email);
            if (email == null) {
                limits.failed(ip,null);
                history.audit(null,"OTP_LOGIN","FAILURE");
                return null;
            }
            var account = account(email).map(Credentials::user);
            Instant now = clock.instant();
            var user = account.filter(SessionService.Identity::allowed).orElse(null);
            var hash = db.sql("""
                select code_hash from login_challenge
                where id=? and account_id=? and expires_at>? and failures<5 for update
                """).params(id,user == null ? null : user.id(),Timestamp.from(now))
                .query((rs,i) -> rs.getBytes(1)).optional();
            if (user == null || hash.isEmpty() || !MessageDigest.isEqual(hash.get(),codes.digest(id,code))) {
                db.sql("update login_challenge set failures=failures+1 where id=? and failures<5").param(id).update();
                limits.failed(ip,email);
                history.audit(account.map(SessionService.Identity::id).orElse(null),"OTP_LOGIN","FAILURE");
                return null;
            }
            db.sql("delete from login_challenge where id=?").param(id).update();
            db.sql("update account set verified_at=? where id=? and verified_at is null")
                .params(Timestamp.from(now),user.id()).update();
            return user.grant();
        });
        if (result == null) throw new AuthFailure(401,"LOGIN_CODE_INVALID");
        return result;
    }

    @jakarta.annotation.PostConstruct
    void initialize() {
        dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    record Credentials(SessionService.Identity user, String hash, boolean verified) {
        @Override public String toString() { return "Credentials[redacted]"; }
    }

    private Optional<Credentials> account(String email) {
        return db.sql("""
            select id, role, status, password_hash, verified_at is not null, credential_version
            from account where email=? for update
            """).param(email).query((rs,i) -> new Credentials(new SessionService.Identity(
                rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getLong(6)),rs.getString(4),rs.getBoolean(5))).optional();
    }

    private SessionService.Grant requireSuccess(SessionService.Grant result) {
        if (result == null) throw new AuthFailure(401,"LOGIN_FAILED");
        return result;
    }

    public SessionService.Grant password(String email, String password, String ip) {
        return requireSuccess(tx.execute(status -> {
            limits.check(ip,email);
            var credentials = account(email);
            boolean matches = passwords.matches(password, credentials.map(Credentials::hash).orElse(dummyHash));
            if (matches && credentials.filter(c -> c.verified() && c.user().allowed()).isPresent())
                return credentials.get().user().grant();
            limits.failed(ip,email);
            history.audit(credentials.map(c -> c.user().id()).orElse(null),"PASSWORD_LOGIN","FAILURE");
            return null;
        }));
    }
}
