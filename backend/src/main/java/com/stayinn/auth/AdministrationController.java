package com.stayinn.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1",produces="application/json")
@Tag(name="Administration",description="Send X-XSRF-TOKEN on POST. Failures return Problem Details.")
@RequiredArgsConstructor
public class AdministrationController {
    private final AccountService accounts;
    private final InvitationService invitations;

    public record AdminInvite(@NotBlank @Size(max=120) @Pattern(regexp=".*\\S.*") String fullName,
                              @NotBlank @Email @Size(max=254) String email) {}
    public record AdminActivation(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{43}") String token,
        @NotNull @Pattern(regexp="[0-9]{10}") String mobile, @Valid @NotNull RecoveryController.NewPassword next) {
        @Override public String toString() { return "AdminActivation[redacted]"; }
    }
    public record Deactivation(@Size(max=128) String currentPassword, @Size(max=500) String reason) {
        @Override public String toString() { return "Deactivation[redacted]"; }
    }

    @PostMapping("/admin-invitations")
    @Operation(summary="API-AUT-12 Admin only. Send or replace a 24-hour invitation.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void inviteAdmin(@Valid @RequestBody AdminInvite input, Authentication auth, HttpServletRequest request) {
        var actor = accounts.admin(auth,request.getSession());
        invitations.invite(actor,input.fullName().strip(),input.email().strip().toLowerCase(Locale.ROOT),AuthController.ip(request));
    }

    @PostMapping("/admin-invitations/accept")
    @Operation(summary="API-AUT-13 Activate from a single-use link. Sign in separately.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activateAdmin(@Valid @RequestBody AdminActivation input) {
        invitations.accept(input.token(),input.mobile(),input.next().password());
    }

    @GetMapping("/users")
    @Operation(summary="API-USR-04 Admin only. Search accounts by name or email. Administrator entries are read-only.",
        description="Zero-based pages, size 10, 25 or 50. Sort by fullName,asc or fullName,desc.")
    public AccountService.AccountPage listAccounts(@RequestParam(defaultValue="") String search,
            @RequestParam(defaultValue="") String role, @RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="10") int size,
            @RequestParam(defaultValue="fullName,asc") String sort, Authentication auth, HttpSession session) {
        accounts.admin(auth,session);
        return accounts.list(search,role,status,page,size,sort);
    }

    @PostMapping("/users/{userId}/deactivate")
    @Operation(summary="API-USR-05 Guest or Partner self-service with current password, or Admin with reason.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateAccount(@PathVariable UUID userId, @Valid @RequestBody Deactivation input,
            Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        if (accounts.change(userId,false,input.reason(),input.currentPassword(),auth,
                request.getSession(),AuthController.ip(request))) RecoveryController.clear(request,response);
    }

    @PostMapping("/users/{userId}/reactivate")
    @Operation(summary="API-USR-06 Admin only. Restore a deactivated Guest or Partner.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactivateAccount(@PathVariable UUID userId, Authentication auth, HttpServletRequest request) {
        accounts.change(userId,true,null,null,auth,request.getSession(),AuthController.ip(request));
    }
}
