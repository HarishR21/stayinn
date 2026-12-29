package com.stayinn.auth;

import java.security.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.*;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class OtpCodes {
    private final MailSender mail;
    private final SecureRandom random = new SecureRandom();
    @Value("${OTP_SECRET}") private String secret;

    String generate() {
        return String.format(Locale.ROOT,"%06d",random.nextInt(1000000));
    }

    byte[] digest(UUID id, String code) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(HexFormat.of().parseHex(secret), "HmacSHA256"));
            return mac.doFinal((id + ":" + code).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    void send(String address, String code, String subject) {
        var message = new SimpleMailMessage();
        message.setFrom("StayInn <accounts@stayinn.local>");
        message.setTo(address);
        message.setSubject(subject);
        message.setText("Your StayInn verification code is " + code + ". It expires within five minutes. Do not share it.");
        mail.send(message);
    }
}
