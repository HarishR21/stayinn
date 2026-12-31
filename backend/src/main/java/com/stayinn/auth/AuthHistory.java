package com.stayinn.auth;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

@Component
@EnableScheduling
@RequiredArgsConstructor
public class AuthHistory {
    private final JdbcClient db;
    private final Clock clock;

    void audit(UUID id, String action, String outcome) {
        UUID actor = id;
        if ("RESET_DELIVERY".equals(action)) {
            record(null,"SYSTEM",id,action,outcome);
            return;
        }
        if ("RESET_REQUEST".equals(action) || "PASSWORD_RESET".equals(action)) {
            // A recipient address or recovery token does not identify the browser's signed-in user.
            var auth = SecurityContextHolder.getContext().getAuthentication();
            actor = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                ? UUID.fromString(auth.getName()) : null;
        }
        String type = actor == null ? "VISITOR" :
            db.sql("select role from account where id=?").param(actor).query(String.class).single();
        record(actor,type,id,action,outcome);
    }

    private void record(UUID actor, String type, UUID target, String action, String outcome) {
        db.sql("insert into auth_audit(occurred_at,actor_type,actor_id,account_id,action,outcome) values (?,?,?,?,?,?)")
            .params(Timestamp.from(clock.instant()),type,actor,target,action,outcome).update();
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void throttled(String email) {
        UUID id = email == null ? null : db.sql("select id from account where email=?")
            .param(email).query(UUID.class).optional().orElse(null);
        audit(id,"AUTHENTICATION","THROTTLED");
    }

    public void decision(UUID actor, String role, UUID target, UUID invitation, String action,
                  String outcome, String reason, String from, String to) {
        db.sql("""
            insert into auth_audit(occurred_at,actor_type,actor_id,account_id,invitation_id,
                action,outcome,reason,from_status,to_status) values (?,?,?,?,?,?,?,?,?,?)
            """).params(Timestamp.from(clock.instant()),role,actor,target,invitation,
                action,outcome,reason,from,to).update();
    }

    @Transactional
    public int cleanup() {
        var now = clock.instant();
        int count=db.sql("delete from admin_invitation where expires_at<=?").param(Timestamp.from(now)).update();
        count+=db.sql("delete from password_reset where expires_at<=?").param(Timestamp.from(now)).update();
        count+=db.sql("delete from login_challenge where expires_at<=?").param(Timestamp.from(now)).update();
        count+=db.sql("delete from registration where expires_at<=?").param(Timestamp.from(now)).update();
        count+=db.sql("update registration set code_hash=null where code_until<=? and code_hash is not null")
            .param(Timestamp.from(now)).update();
        count+=db.sql("delete from auth_attempt where occurred_at<=?").param(Timestamp.from(now.minusSeconds(900))).update();
        return count;
    }
}
