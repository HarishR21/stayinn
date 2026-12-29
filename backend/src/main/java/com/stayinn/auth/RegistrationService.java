package com.stayinn.auth;

import java.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class RegistrationService {
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final PasswordEncoder passwords;
    private final MailSender mail;
    private final Clock clock;
    private final AuthHistory history;
    private final SecureRandom random = new SecureRandom();
    @Value("${OTP_SECRET}") private String secret;

    public record Challenge(UUID registrationId, Instant expiresAt, Instant resendAt, Instant registrationExpiresAt) {}

    private byte[] digest(UUID id, String code) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(HexFormat.of().parseHex(secret), "HmacSHA256"));
            return mac.doFinal((id + ":" + code).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void lock(String subject) {
        db.sql("select pg_advisory_xact_lock(hashtextextended(?,0))").param(subject)
            .query((rs, i) -> true).single();
    }

    private int count(String subject, String action, Instant since) {
        return db.sql("select count(*) from auth_attempt where subject=? and action=? and occurred_at>?")
            .params(subject, action, Timestamp.from(since)).query(Integer.class).single();
    }

    private void record(String subject, String action, Instant now) {
        db.sql("insert into auth_attempt values (?,?,?)").params(subject, action, Timestamp.from(now)).update();
    }

    private String email(UUID id) {
        return db.sql("select email from registration where id=?").param(id).query(String.class)
            .optional().orElseThrow(() -> new AuthFailure(400, "REGISTRATION_EXPIRED"));
    }

    public Challenge send(RegistrationInput input, UUID previous, String ip) {
        String address = input == null ? email(previous) : input.email();
        UUID id = previous == null ? UUID.randomUUID() : previous;
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1000000));
        // Persist request limits even for duplicate addresses and failed mail delivery.
        tx.executeWithoutResult(status -> {
            lock(ip);
            Instant now = clock.instant();
            if (count(ip, "REQUEST", now.minusSeconds(900)) >= 30) throw new AuthFailure(429, "RATE_LIMITED");
            record(ip, "REQUEST", now);
        });
        Challenge result = tx.execute(status -> {
            lock(address);
            Instant now = clock.instant();
            if (db.sql("select exists(select 1 from account where email=?)").param(address).query(Boolean.class).single())
                throw new AuthFailure(409, "ACCOUNT_EXISTS");
            if (count(address, "SEND", now.minusSeconds(60)) > 0 ||
                count(address, "SEND", now.minusSeconds(900)) >= 5) throw new AuthFailure(429, "RATE_LIMITED");
            Instant end = now.plusSeconds(900);
            if (previous != null) {
                end = db.sql("select expires_at from registration where id=? and expires_at>?")
                    .params(id, Timestamp.from(now)).query(Timestamp.class).optional()
                    .orElseThrow(() -> new AuthFailure(400, "REGISTRATION_EXPIRED")).toInstant();
            } else {
                db.sql("delete from registration where email=?").param(address).update();
                db.sql("""
                    insert into registration(id,email,full_name,mobile,password_hash,expires_at,code_until)
                    values (?,?,?,?,?,?,?)
                    """).params(id,address,input.fullName(),"+91"+input.mobile(),passwords.encode(input.password()),
                            Timestamp.from(end),Timestamp.from(now)).update();
            }
            Instant until = now.plusSeconds(300).isBefore(end) ? now.plusSeconds(300) : end;
            db.sql("update registration set code_hash=?,code_until=?,failures=0 where id=?")
                .params(digest(id,code), Timestamp.from(until),id).update();
            record(address,"SEND",now);
            return new Challenge(id,until,now.plusSeconds(60),end);
        });
        var message = new SimpleMailMessage();
        message.setFrom("StayInn <accounts@stayinn.local>");
        message.setTo(address);
        message.setSubject("Verify your StayInn email");
        message.setText("Your StayInn verification code is " + code + ". It expires within five minutes. Do not share it.");
        try {
            mail.send(message);
        } catch (MailException ex) {
            db.sql("update registration set code_hash=null where id=? and code_hash=?").params(id,digest(id,code)).update();
            throw new AuthFailure(503,"DELIVERY_FAILED");
        }
        return result;
    }

    public UUID verify(UUID id, String code, String ip) {
        String address = email(id);
        UUID account = tx.execute(status -> {
            lock(ip);
            lock(address);
            Instant now = clock.instant();
            Instant since = now.minusSeconds(900);
            if (count(address,"FAIL",since) >= 5 || count(ip,"FAIL",since) >= 5)
                throw new AuthFailure(429,"RATE_LIMITED");
            var hash = db.sql("""
                select code_hash from registration where id=? and code_hash is not null
                and failures < 5 and code_until>? and expires_at>? for update
                """).params(id, Timestamp.from(now), Timestamp.from(now))
                .query((rs,i) -> rs.getBytes(1)).optional()
                .orElseThrow(() -> new AuthFailure(400,"CODE_INVALID"));
            if (!MessageDigest.isEqual(hash, digest(id,code))) {
                db.sql("update registration set failures=failures+1 where id=?").param(id).update();
                record(ip,"FAIL",now);
                record(address,"FAIL",now);
                return null; // Commit failed attempts before returning an error.
            }
            UUID user = UUID.randomUUID();
            int created = db.sql("""
                insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
                select ?,email,full_name,mobile,password_hash,'GUEST','ACTIVE',? from registration
                where id=? on conflict(email) do nothing
                """).params(user, Timestamp.from(now), id).update();
            if (created != 1) throw new AuthFailure(409,"ACCOUNT_EXISTS");
            db.sql("delete from registration where id=?").param(id).update();
            history.audit(user,"REGISTRATION","SUCCESS");
            return user;
        });
        if (account == null) throw new AuthFailure(400,"CODE_INVALID");
        return account;
    }
}
