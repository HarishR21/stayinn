package com.stayinn.auth;

import java.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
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
    private final OtpCodes codes;
    private final Clock clock;
    private final AuthHistory history;
    private final com.stayinn.partner.PartnerService partners;


    public record Challenge(UUID registrationId, Instant expiresAt, Instant resendAt, Instant registrationExpiresAt) {}

    private final AuthLimits limits;

    private String email(UUID id) {
        return db.sql("select email from registration where id=?").param(id).query(String.class)
            .optional().orElseThrow(() -> new AuthFailure(400, "REGISTRATION_EXPIRED"));
    }

    public Challenge send(RegistrationInput input, UUID previous, String ip) {
        String address = input == null ? email(previous) : input.email();
        UUID id = previous == null ? UUID.randomUUID() : previous;
        String code = codes.generate();
        // Persist request limits even for duplicate addresses and failed mail delivery.
        tx.executeWithoutResult(status -> {
            limits.lock(ip);
            Instant now = clock.instant();
            if (limits.count(ip, "REQUEST", now.minusSeconds(900)) >= 30) throw new AuthFailure(429, "RATE_LIMITED");
            limits.record(ip, "REQUEST", now);
        });
        Challenge result = tx.execute(status -> {
            limits.lock(address);
            Instant now = clock.instant();
            if (db.sql("select exists(select 1 from account where email=?)").param(address).query(Boolean.class).single())
                throw new AuthFailure(409, "ACCOUNT_EXISTS");
            if (limits.count(address, "SEND", now.minusSeconds(60)) > 0 ||
                limits.count(address, "SEND", now.minusSeconds(900)) >= 5) throw new AuthFailure(429, "RATE_LIMITED");
            Instant end = now.plusSeconds(900);
            if (previous != null) {
                end = db.sql("select expires_at from registration where id=? and expires_at>?")
                    .params(id, Timestamp.from(now)).query(Timestamp.class).optional()
                    .orElseThrow(() -> new AuthFailure(400, "REGISTRATION_EXPIRED")).toInstant();
            } else {
                db.sql("delete from registration where email=?").param(address).update();
                db.sql("""
                    insert into registration(id,email,full_name,mobile,password_hash,expires_at,code_until,business_name)
                    values (?,?,?,?,?,?,?,?)
                    """).params(id,address,input.fullName(),"+91"+input.mobile(),passwords.encode(input.password()),
                            Timestamp.from(end),Timestamp.from(now),input.businessName()).update();
            }
            Instant until = now.plusSeconds(300).isBefore(end) ? now.plusSeconds(300) : end;
            db.sql("update registration set code_hash=?,code_until=?,failures=0 where id=?")
                .params(codes.digest(id,code), Timestamp.from(until),id).update();
            limits.record(address,"SEND",now);
            return new Challenge(id,until,now.plusSeconds(60),end);
        });
        try {
            codes.send(address,code,"Verify your StayInn email");
        } catch (MailException ex) {
            db.sql("update registration set code_hash=null where id=? and code_hash=?").params(id,codes.digest(id,code)).update();
            throw new AuthFailure(503,"DELIVERY_FAILED");
        }
        return result;
    }

    public UUID verify(UUID id, String code, String ip) {
        String address = email(id);
        UUID account = tx.execute(status -> {
            limits.check(ip,address);
            Instant now = clock.instant();
            var hash = db.sql("""
                select code_hash from registration where id=? and code_hash is not null
                and failures < 5 and code_until>? and expires_at>? for update
                """).params(id, Timestamp.from(now), Timestamp.from(now))
                .query((rs,i) -> rs.getBytes(1)).optional()
                .orElseThrow(() -> new AuthFailure(400,"CODE_INVALID"));
            if (!MessageDigest.isEqual(hash, codes.digest(id,code))) {
                db.sql("update registration set failures=failures+1 where id=?").param(id).update();
                limits.failed(ip,address);
                return null; // Commit failed attempts before returning an error.
            }
            UUID user = UUID.randomUUID();
            int created = db.sql("""
                insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
                select ?,email,full_name,mobile,password_hash,
                    case when business_name is null then 'GUEST' else 'PARTNER' end,
                    case when business_name is null then 'ACTIVE' else 'PENDING_APPROVAL' end,? from registration
                where id=? on conflict(email) do nothing
                """).params(user, Timestamp.from(now), id).update();
            if (created != 1) throw new AuthFailure(409,"ACCOUNT_EXISTS");
            int partner = db.sql("""
                insert into partner_profile(account_id,application_id,business_name,submitted_at)
                select ?,?,business_name,? from registration where id=? and business_name is not null
                """)
                .params(user,UUID.randomUUID(),Timestamp.from(now),id).update();
            if (partner==1) partners.submitted(user);
            db.sql("delete from registration where id=?").param(id).update();
            history.audit(user,"REGISTRATION","SUCCESS");
            return user;
        });
        if (account == null) throw new AuthFailure(400,"CODE_INVALID");
        return account;
    }
}
