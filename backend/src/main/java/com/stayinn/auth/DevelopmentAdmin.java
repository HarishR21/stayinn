package com.stayinn.auth;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("development")
class DevelopmentAdmin implements ApplicationRunner {
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final AuthHistory history;
    @Value("${TEST_ADMIN_PASSWORD:}") private String password;

    DevelopmentAdmin(JdbcClient db, PasswordEncoder encoder, AuthHistory history) {
        this.db = db;
        this.encoder = encoder;
        this.history = history;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.isBlank()) return;
        if (password.length()<12 || password.length()>128 ||
                !password.matches("(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\\s]).*"))
            throw new IllegalStateException("Invalid development Admin configuration");
        UUID id = UUID.randomUUID();
        int created = db.sql("""
            insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
            values (?,'admin@example.test','Development Admin','+910000000000',?,'ADMIN','ACTIVE',now())
            on conflict(email) do nothing
            """).params(id,encoder.encode(password)).update();
        if (created == 1) history.decision(null,"SYSTEM",id,null,"DEVELOPMENT_ADMIN","SUCCESS",null,null,"ACTIVE");
    }
}
