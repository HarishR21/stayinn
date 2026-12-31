package com.stayinn.auth;

import com.stayinn.jobs.PrivateSweeps;
import org.springframework.core.env.Environment;
import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SessionService {
    private final JdbcClient db;
    private final Clock clock;
    private final AuthHistory history;
    private final Environment environment;

    public record SessionInfo(String role, String status, int idleMinutes, Instant expiresAt,boolean manualJobs) {}
    public record Grant(UUID id, long version) {}
    record Identity(UUID id, String role, String status, long version) {
        Grant grant() { return new Grant(id,version); }
        boolean allowed() {
            return status.equals("ACTIVE") || (role.equals("PARTNER") &&
                Set.of("PENDING_APPROVAL","REJECTED").contains(status));
        }
        String authority() {
            return status.equals("ACTIVE") ? "ROLE_"+role : "ROLE_RESTRICTED_PARTNER";
        }
        int idle() { return role.equals("ADMIN") ? 15 : 30; }
        int hours() {
            return switch (role) {
                case "GUEST" -> 24;
                case "PARTNER" -> 12;
                case "ADMIN" -> 8;
                default -> throw new AuthFailure(403,"ACCESS_DENIED");
            };
        }
    }

    private SessionInfo info(Identity user,Instant end) {
        return new SessionInfo(user.role,user.status,user.idle(),end,
            "ADMIN".equals(user.role) && PrivateSweeps.enabled(environment));
    }

    private Identity identity(UUID id) {
        return db.sql("select role,status,credential_version from account where id=? and verified_at is not null")
            .param(id).query((rs,i) -> new Identity(id,rs.getString(1),rs.getString(2),rs.getLong(3)))
            .optional().filter(Identity::allowed).orElseThrow(() -> new AuthFailure(403,"ACCESS_DENIED"));
    }

    public void revokeAll(UUID id) {
        db.sql("delete from spring_session where principal_name=?").param(id.toString()).update();
        db.sql("delete from login_challenge where account_id=?").param(id).update();
        db.sql("delete from password_reset where account_id=?").param(id).update();
    }

    SessionInfo start(Grant grant, String method, HttpServletRequest request, HttpServletResponse response) {
        UUID id = grant.id();
        Identity user = identity(id);
        if (grant.version() != user.version()) throw new AuthFailure(401,"AUTHENTICATION_REQUIRED");
        if (request.getSession(false) != null) request.getSession().invalidate();
        var session = request.getSession(true);
        session.setMaxInactiveInterval(user.idle()*60);
        Instant now = clock.instant();
        Instant end = now.plusSeconds(user.hours()*3600L);
        session.setAttribute("credentialVersion",grant.version());
        session.setAttribute("absoluteExpiry",end);
        session.setAttribute("lastActivity",now);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(id.toString(),null,
            List.of(new SimpleGrantedAuthority(user.authority()))));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context,request,response);
        CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null,request,response);
        history.audit(id,method,"SUCCESS");
        return info(user,end);
    }

    public SessionInfo current(HttpSession session, Authentication authentication) {
        UUID id;
        try {
            id = UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException invalid) {
            throw new AuthFailure(403,"ACCESS_DENIED");
        }
        var user = identity(id);
        // A concurrent login may persist its JDBC session after revocation.
        Long version = (Long) session.getAttribute("credentialVersion");
        if ((version == null ? 0L : version) != user.version()) {
            session.invalidate();
            SecurityContextHolder.clearContext();
            throw new AuthFailure(401,"AUTHENTICATION_REQUIRED");
        }
        if (!authentication.getAuthorities().contains(new SimpleGrantedAuthority(user.authority())))
            throw new AuthFailure(403,"ACCESS_DENIED");
        return info(user,(Instant) session.getAttribute("absoluteExpiry"));
    }
}
