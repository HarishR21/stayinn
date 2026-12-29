package com.stayinn.auth;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1", produces = "application/json")
@Tag(name = "Auth", description = "Use GET /csrf before mutations and after authentication changes. Send X-XSRF-TOKEN with the XSRF-TOKEN cookie value. Registration currently supports Guests only.")
@RequiredArgsConstructor
public class AuthController {
    private final RegistrationService registrations;
    private final JdbcClient db;
    private final Clock clock;
    private final AuthHistory history;

    public record Verification(@NotNull @Pattern(regexp="[0-9]{6}") String code) {
        @Override public String toString() { return "Verification[redacted]"; }
    }
    public record GuestProfile(UUID id, String fullName, String email, String mobile, boolean verified) {}
    public record GuestSession(String role, String status, int idleMinutes, Instant expiresAt) {}

    private String ip(HttpServletRequest request) {
        return "ip:" + Objects.requireNonNullElse(request.getHeader("X-Real-IP"),request.getRemoteAddr());
    }

    @GetMapping("/csrf")
    public Map<String,String> csrf(@io.swagger.v3.oas.annotations.Parameter(hidden = true) CsrfToken token) {
        return Map.of("token",token.getToken());
    }

    @PostMapping("/registrations")
    public RegistrationService.Challenge registerGuest(@Valid @RequestBody RegistrationInput body,
                                                        HttpServletRequest request) {
        return registrations.send(body,null,ip(request));
    }

    @PostMapping("/registrations/{registrationId}/resend")
    public RegistrationService.Challenge resendCode(@PathVariable UUID registrationId, HttpServletRequest request) {
        return registrations.send(null,registrationId,ip(request));
    }

    @PostMapping("/registrations/{registrationId}/verify")
    public GuestSession verifyGuest(@PathVariable UUID registrationId, @Valid @RequestBody Verification body,
                                    HttpServletRequest request, HttpServletResponse response) {
        UUID id;
        try {
            id = registrations.verify(registrationId,body.code(),ip(request));
        } catch (AuthFailure failure) {
            history.audit(null,"REGISTRATION_LOGIN","FAILURE");
            throw failure;
        }
        if (request.getSession(false) != null) request.getSession().invalidate();
        var session = request.getSession(true);
        session.setMaxInactiveInterval(1800);
        Instant end = clock.instant().plusSeconds(86400);
        session.setAttribute("absoluteExpiry",end);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(id.toString(),null,
            List.of(new SimpleGrantedAuthority("ROLE_GUEST"))));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context,request,response);
        CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null,request,response);
        history.audit(id,"REGISTRATION_LOGIN","SUCCESS");
        return new GuestSession("GUEST","ACTIVE",30,end);
    }

    @GetMapping("/sessions/current")
    public GuestSession currentSession(HttpSession session, Authentication authentication) {
        myProfile(authentication);
        return new GuestSession("GUEST","ACTIVE",30,(Instant) session.getAttribute("absoluteExpiry"));
    }

    @GetMapping("/users/me")
    public GuestProfile myProfile(Authentication authentication) {
        return db.sql("select id,full_name,email,mobile from account where id=? and role='GUEST' and status='ACTIVE'")
            .param(UUID.fromString(authentication.getName()))
            .query((rs,i) -> new GuestProfile(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4),true))
            .optional().orElseThrow(() -> new AuthFailure(403,"ACCESS_DENIED"));
    }

    @DeleteMapping("/sessions/current")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signOut(HttpServletRequest request, HttpServletResponse response) {
        history.audit(UUID.fromString(request.getUserPrincipal().getName()),"LOGOUT","SUCCESS");
        request.getSession().invalidate();
        SecurityContextHolder.clearContext();
        CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null,request,response);
    }
}
