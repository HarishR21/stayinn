package com.stayinn.auth;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1", produces = "application/json")
@Tag(name = "Auth", description = "Use GET /csrf before mutations and after authentication changes. Send X-XSRF-TOKEN with the XSRF-TOKEN cookie value. Partner registration requires registrationType PARTNER and businessName.")
@RequiredArgsConstructor
public class AuthController {
    private final RegistrationService registrations;
    private final JdbcClient db;
    private final SessionService sessions;
    private final AuthHistory history;
    private final ProfileService profiles;

    @PatchMapping("/users/me")
    public GuestProfile updateProfile(@Valid @RequestBody ProfileService.ProfileUpdate input,
                                      HttpSession session, Authentication authentication) {
        profiles.update(session,authentication,input);
        return myProfile(session,authentication);
    }

    public record Verification(@NotNull @Pattern(regexp="[0-9]{6}") String code) {
        @Override public String toString() { return "Verification[redacted]"; }
    }
    public record GuestProfile(UUID id, String fullName, String email, String mobile, boolean verified) {}

    static String ip(HttpServletRequest request) {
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
    public SessionService.SessionInfo verifyGuest(@PathVariable UUID registrationId, @Valid @RequestBody Verification body,
                                    HttpServletRequest request, HttpServletResponse response) {
        UUID id;
        try {
            id = registrations.verify(registrationId,body.code(),ip(request));
        } catch (AuthFailure failure) {
            history.audit(null,"REGISTRATION_LOGIN","FAILURE");
            throw failure;
        }
        return sessions.start(new SessionService.Grant(id,0),"REGISTRATION_LOGIN",request,response);
    }

    @GetMapping("/sessions/current")
    public SessionService.SessionInfo currentSession(HttpSession session, Authentication authentication) {
        return sessions.current(session,authentication);
    }

    @GetMapping("/users/me")
    public GuestProfile myProfile(HttpSession session, Authentication authentication) {
        sessions.current(session,authentication);
        return db.sql("select id,full_name,email,mobile from account where id=? and verified_at is not null and status='ACTIVE'")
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
