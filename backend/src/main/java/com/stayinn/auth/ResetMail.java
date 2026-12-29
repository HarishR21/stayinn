package com.stayinn.auth;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component
@EnableAsync
@RequiredArgsConstructor
public class ResetMail {
    private final MailSender mail;
    private final JdbcClient db;
    private final AuthHistory history;
    @Value("${PUBLIC_ORIGIN:https://localhost:8443}") private String origin;

    @Async
    public void send(UUID id, String email, String token, byte[] hash) {
        var message = new SimpleMailMessage();
        message.setFrom("StayInn <accounts@stayinn.local>");
        message.setTo(email);
        message.setSubject("Reset your StayInn password");
        message.setText("Use this link within 15 minutes to choose a new password.\n\n" +
            origin + "/reset-password#" + token +
            "\n\nOnly the latest link works. If you didn't request this, ignore this email.");
        try {
            mail.send(message);
        } catch (MailException failure) {
            db.sql("delete from password_reset where account_id=? and token_hash=?").params(id,hash).update();
            history.audit(id,"RESET_DELIVERY","FAILURE");
        }
    }
}
