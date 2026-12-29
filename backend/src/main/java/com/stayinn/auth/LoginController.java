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

    @PostMapping("/sessions/password")
    public SessionService.SessionInfo signIn(@Valid @RequestBody PasswordLogin input,
                                             HttpServletRequest request, HttpServletResponse response) {
        var id = login.password(normalize(input.email()),input.password(),AuthController.ip(request));
        return sessions.start(id,"PASSWORD_LOGIN",request,response);
    }
}
