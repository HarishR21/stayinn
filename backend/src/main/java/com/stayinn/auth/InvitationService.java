package com.stayinn.auth;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class InvitationService {
    private final JdbcClient db;
    private final AuthLimits limits;
    private final AuthHistory history;
    private final TransactionTemplate tx;
    private final PasswordEncoder passwords;
    private final Clock clock;
    private final MailSender mail;
    @Value("${PUBLIC_ORIGIN:https://localhost:8443}") private String origin;

    void invite(UUID actor, String name, String email, String ip) {
        UUID invitation = UUID.randomUUID();
        String token = LinkToken.generate();
        tx.executeWithoutResult(status -> {
            var now = limits.reserveSend(ip,email,"INVITE_SEND");
            if (db.sql("select exists(select 1 from account where email=?)").param(email).query(Boolean.class).single())
                throw new AuthFailure(409,"ACCOUNT_EXISTS");
            db.sql("""
                insert into admin_invitation(id,email,full_name,invited_by,token_hash,expires_at)
                values (?,?,?,?,?,?) on conflict(email) do update set id=excluded.id,
                    full_name=excluded.full_name, invited_by=excluded.invited_by,
                    token_hash=excluded.token_hash, expires_at=excluded.expires_at
                """).params(invitation,email,name,actor,LinkToken.digest(token),Timestamp.from(now.plusSeconds(86400))).update();
            history.decision(actor,"ADMIN",null,invitation,"ADMIN_INVITE","ACCEPTED",null,null,null);
        });
        var message = new SimpleMailMessage();
        message.setFrom("StayInn <accounts@stayinn.local>");
        message.setTo(email);
        message.setSubject("Activate your StayInn Admin account");
        message.setText("Use the latest link within 24 hours to set up your Admin account.\n\n"
            + origin + "/activate-admin#" + token + "\n\nIf you did not expect this invitation, ignore it.");
        try {
            mail.send(message);
        } catch (MailException ex) {
            db.sql("delete from admin_invitation where id=?").param(invitation).update();
            history.decision(null,"SYSTEM",null,invitation,"INVITATION_DELIVERY","FAILURE",null,null,null);
            throw new AuthFailure(503,"INVITATION_DELIVERY_FAILED");
        }
    }

    void accept(String token, String mobile, String password) {
        byte[] hash = LinkToken.digest(token);
        AuthFailure invalid = new AuthFailure(400,"INVITATION_INVALID");
        tx.executeWithoutResult(status -> {
            String email = db.sql("select email from admin_invitation where token_hash=?")
                .param(hash).query(String.class).optional().orElseThrow(() -> invalid);
            // Serialize against registration, reissue and another acceptance for this email.
            limits.lock(email);
            var now = Timestamp.from(clock.instant());
            record Invite(UUID id, String name) {}
            Invite invitation = db.sql("""
                delete from admin_invitation where token_hash=? and expires_at>? returning id,full_name
                """).params(hash,now).query((rs,i) -> new Invite(rs.getObject(1,UUID.class),rs.getString(2))).optional().orElseThrow(() -> invalid);
            UUID account = UUID.randomUUID();
            int created = db.sql("""
                insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
                values (?,?,?,?,?,'ADMIN','ACTIVE',?) on conflict(email) do nothing
                """).params(account,email,invitation.name(),"+91"+mobile,passwords.encode(password),now).update();
            if (created != 1) throw new AuthFailure(409,"ACCOUNT_EXISTS");
            db.sql("delete from registration where email=?").param(email).update();
            history.decision(account,"ADMIN",account,invitation.id(),"ADMIN_ACTIVATE","SUCCESS",null,null,"ACTIVE");
        });
    }
}
