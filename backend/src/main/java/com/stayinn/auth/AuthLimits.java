package com.stayinn.auth;

import java.sql.Timestamp;
import java.time.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class AuthLimits {
    private final JdbcClient db;
    private final Clock clock;
    private final AuthHistory history;

    void lock(String subject) {
        db.sql("select pg_advisory_xact_lock(hashtextextended(?,0))").param(subject)
            .query((rs, i) -> true).single();
    }

    int count(String subject, String action, Instant since) {
        return db.sql("select count(*) from auth_attempt where subject=? and action=? and occurred_at>?")
            .params(subject, action, Timestamp.from(since)).query(Integer.class).single();
    }

    void record(String subject, String action, Instant now) {
        db.sql("insert into auth_attempt values (?,?,?)").params(subject, action, Timestamp.from(now)).update();
    }

    // All callers hold a transaction and acquire IP before email.
    void check(String ip, String email) {
        lock(ip);
        if (email != null) lock(email);
        Instant since = clock.instant().minusSeconds(900);
        if (count(ip,"FAIL",since) >= 5 || (email != null && count(email,"FAIL",since) >= 5)) {
            history.throttled(email);
            throw new AuthFailure(429,"RATE_LIMITED");
        }
    }

    void failed(String ip, String email) {
        Instant now = clock.instant();
        record(ip,"FAIL",now);
        if (email != null) record(email,"FAIL",now);
    }

    Instant reserveSend(String ip, String email, String action) {
        lock(ip);
        lock(email);
        Instant now = clock.instant();
        if (count(ip,"REQUEST",now.minusSeconds(900)) >= 30 ||
            count(email,action,now.minusSeconds(60)) > 0 || count(email,action,now.minusSeconds(900)) >= 5)
            throw new AuthFailure(429,"RATE_LIMITED");
        record(ip,"REQUEST",now);
        record(email,action,now);
        return now;
    }
}
