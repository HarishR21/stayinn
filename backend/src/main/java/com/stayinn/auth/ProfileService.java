package com.stayinn.auth;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {
    private final JdbcClient db;
    private final SessionService sessions;
    private final AuthHistory history;

    public record ProfileUpdate(@Size(max=120) @Pattern(regexp=".*\\S.*") String fullName,
                                @Pattern(regexp="[0-9]{10}") String mobile) {
        @AssertTrue @com.fasterxml.jackson.annotation.JsonIgnore
        public boolean isSupplied() { return fullName != null || mobile != null; }
    }

    @Transactional
    public void update(HttpSession session, Authentication authentication, ProfileUpdate input) {
        UUID id = UUID.fromString(authentication.getName());
        db.sql("select id from account where id=? for update").param(id).query(UUID.class).single();
        sessions.current(session,authentication);
        int changed = db.sql("""
            update account set full_name=coalesce(?,full_name), mobile=coalesce(?,mobile)
            where id=? and status='ACTIVE'
            """).params(input.fullName()==null ? null : input.fullName().strip(),
                input.mobile()==null ? null : "+91"+input.mobile(),id).update();
        if (changed != 1) throw new AuthFailure(403,"ACCESS_DENIED");
        history.audit(id,"PROFILE_UPDATE","SUCCESS");
    }
}
