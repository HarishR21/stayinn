package com.stayinn.auth;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@EnableScheduling
@RequiredArgsConstructor
public class AuthHistory {
    private final JdbcClient db;
    private final Clock clock;

    void audit(UUID id, String action, String outcome) {
        String actor = id == null ? "VISITOR" :
            db.sql("select role from account where id=?").param(id).query(String.class).single();
        db.sql("insert into auth_audit(occurred_at,actor_type,account_id,action,outcome) values (?,?,?,?,?)")
            .params(Timestamp.from(clock.instant()),actor,id,action,outcome).update();
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void throttled(String email) {
        UUID id = email == null ? null : db.sql("select id from account where email=?")
            .param(email).query(UUID.class).optional().orElse(null);
        audit(id,"AUTHENTICATION","THROTTLED");
    }

    @Scheduled(cron = "0 0 * * * *", zone = "UTC")
    @Transactional
    public void cleanup() {
        var now = clock.instant();
        db.sql("delete from password_reset where expires_at<=?").param(Timestamp.from(now)).update();
        db.sql("delete from login_challenge where expires_at<=?").param(Timestamp.from(now)).update();
        db.sql("delete from registration where expires_at<=?").param(Timestamp.from(now)).update();
        db.sql("update registration set code_hash=null where code_until<=? and code_hash is not null")
            .param(Timestamp.from(now)).update();
        db.sql("delete from auth_attempt where occurred_at<=?").param(Timestamp.from(now.minusSeconds(900))).update();
    }
}
