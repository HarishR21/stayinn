package com.stayinn.auth;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1", produces="application/json")
@Tag(name="Auth")
@RequiredArgsConstructor
public class RecoveryController {
    private final PasswordService passwords;
    private final ResetService resets;

    @PostMapping("/password-resets")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPasswordReset(@Valid @RequestBody LoginController.LoginEmail input,
                                     HttpServletRequest request) {
        resets.request(input.email().strip().toLowerCase(java.util.Locale.ROOT),AuthController.ip(request));
    }

    public record NewPassword(
        @NotNull @Size(min=12,max=128)
        @Pattern(regexp="(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\\s]).*") String password,
        @NotNull @Size(max=128) String confirmPassword) {
        @AssertTrue @com.fasterxml.jackson.annotation.JsonIgnore
        public boolean isMatching() { return password != null && password.equals(confirmPassword); }
        @Override public String toString() { return "NewPassword[redacted]"; }
    }

    public record PasswordChange(@NotBlank @Size(max=128) String currentPassword,
                                 @Valid @NotNull NewPassword next) {
        @Override public String toString() { return "PasswordChange[redacted]"; }
    }

    @PostMapping("/users/me/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody PasswordChange body, Authentication auth,
                               HttpServletRequest request, HttpServletResponse response) {
        passwords.change(auth,request.getSession(),AuthController.ip(request),
            body.currentPassword(),body.next().password());
        clear(request,response);
    }

    public record ResetCompletion(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{43}") String token,
                                  @Valid @NotNull NewPassword next) {
        @Override public String toString() { return "ResetCompletion[redacted]"; }
    }

    @PostMapping("/password-resets/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void completePasswordReset(@Valid @RequestBody ResetCompletion body,
                                      HttpServletRequest request, HttpServletResponse response) {
        var id = resets.complete(body.token(),body.next().password());
        var principal = request.getUserPrincipal();
        if (principal != null && id.toString().equals(principal.getName())) clear(request,response);
    }

    private void clear(HttpServletRequest request, HttpServletResponse response) {
        if (request.getSession(false) != null) request.getSession().invalidate();
        SecurityContextHolder.clearContext();
        CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null,request,response);
    }
}
