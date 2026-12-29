package com.stayinn.auth;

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

    public record SessionInfo(String role, String status, int idleMinutes, Instant expiresAt) {}
    record Identity(UUID id, String role, String status) {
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
        SessionInfo info(Instant end) { return new SessionInfo(role,status,idle(),end); }
    }

    private Identity identity(UUID id) {
        return db.sql("select role,status from account where id=? and verified_at is not null")
            .param(id).query((rs,i) -> new Identity(id,rs.getString(1),rs.getString(2)))
            .optional().filter(Identity::allowed).orElseThrow(() -> new AuthFailure(403,"ACCESS_DENIED"));
    }

    SessionInfo start(UUID id, String method, HttpServletRequest request, HttpServletResponse response) {
        Identity user = identity(id);
        if (request.getSession(false) != null) request.getSession().invalidate();
        var session = request.getSession(true);
        session.setMaxInactiveInterval(user.idle()*60);
        Instant now = clock.instant();
        Instant end = now.plusSeconds(user.hours()*3600L);
        session.setAttribute("absoluteExpiry",end);
        session.setAttribute("lastActivity",now);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(id.toString(),null,
            List.of(new SimpleGrantedAuthority(user.authority()))));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context,request,response);
        CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null,request,response);
        history.audit(id,method,"SUCCESS");
        return user.info(end);
    }

    SessionInfo current(HttpSession session, Authentication authentication) {
        UUID id;
        try {
            id = UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException invalid) {
            throw new AuthFailure(403,"ACCESS_DENIED");
        }
        var user = identity(id);
        if (!authentication.getAuthorities().contains(new SimpleGrantedAuthority(user.authority())))
            throw new AuthFailure(403,"ACCESS_DENIED");
        return user.info((Instant) session.getAttribute("absoluteExpiry"));
    }
}
