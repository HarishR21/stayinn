package com.stayinn.auth;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1", produces="application/json")
@Tag(name="Auth")
@RequiredArgsConstructor
public class LoginController {
    private final LoginService login;
    private final SessionService sessions;

    public record PasswordLogin(@Email @NotBlank @Size(max=254) String email,
                                @NotBlank @Size(max=128) String password) {
        @Override public String toString() { return "PasswordLogin[redacted]"; }
    }

    private String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }

    public record LoginEmail(@Email @NotBlank @Size(max=254) String email) {}

    @PostMapping("/login-challenges")
    public LoginService.LoginChallenge requestLoginCode(@Valid @RequestBody LoginEmail input,
                                                          HttpServletRequest request) {
        return login.send(normalize(input.email()),AuthController.ip(request));
    }

    @PostMapping("/login-challenges/{challengeId}/verify")
    public SessionService.SessionInfo verifyLoginCode(@PathVariable UUID challengeId,
            @Valid @RequestBody AuthController.Verification input, HttpServletRequest request,
            HttpServletResponse response) {
        UUID id = login.verify(challengeId,input.code(),AuthController.ip(request));
        return sessions.start(id,"OTP_LOGIN",request,response);
    }

    @PostMapping("/sessions/password")
    public SessionService.SessionInfo signIn(@Valid @RequestBody PasswordLogin input,
                                             HttpServletRequest request, HttpServletResponse response) {
        var id = login.password(normalize(input.email()),input.password(),AuthController.ip(request));
        return sessions.start(id,"PASSWORD_LOGIN",request,response);
    }
}
