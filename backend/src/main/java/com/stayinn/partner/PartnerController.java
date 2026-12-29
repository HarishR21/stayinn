package com.stayinn.partner;

import com.stayinn.auth.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/partner-applications",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Partners",description="Authenticated session required. Send X-XSRF-TOKEN for POST. Errors use Problem Details including 409 APPLICATION_STATE for stale reviews.")
public class PartnerController {
    private final PartnerService partners;
    private final SessionService sessions;
    private final AccountService accounts;

    private UUID applicant(HttpSession session,Authentication auth) {
        var info=sessions.current(session,auth);
        if (!"PARTNER".equals(info.role()) || "ACTIVE".equals(info.status()))
            throw new AuthFailure(403,"ACCESS_DENIED");
        return UUID.fromString(auth.getName());
    }

    @GetMapping("/mine")
    @Operation(summary="API-PRT-01 Pending or rejected applicant reads own application")
    public PartnerService.Application myApplication(HttpSession session,Authentication auth) {
        return partners.mine(applicant(session,auth));
    }

    @PostMapping("/mine/resubmit")
    @Operation(summary="API-PRT-02 Rejected applicant corrects the current revision")
    public PartnerService.Application resubmitApplication(@Valid @RequestBody PartnerService.Correction input,
                                                         HttpSession session,Authentication auth) {
        return partners.resubmit(applicant(session,auth),input);
    }

    @GetMapping
    @Operation(summary="API-PRT-03 Admin reviews applications by status, oldest first",
        description="PENDING_APPROVAL, REJECTED or APPROVED. Zero-based page, size 10, 25 or 50.")
    public PartnerService.Page partnerQueue(@RequestParam(defaultValue="PENDING_APPROVAL") String status,
                                           @RequestParam(defaultValue="") String search,
                                           @RequestParam(defaultValue="0") int page,
                                           @RequestParam(defaultValue="10") int size,
                                           HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return partners.list(status,search,page,size);
    }

    @PostMapping("/{applicationId}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-PRT-04 Admin approves a pending revision and ends restricted sessions")
    public void approvePartner(@PathVariable UUID applicationId,HttpSession session,Authentication auth) {
        partners.decide(accounts.admin(auth,session),applicationId,null);
    }

    @PostMapping("/{applicationId}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-PRT-05 Admin rejects a pending revision with a reason")
    public void rejectPartner(@PathVariable UUID applicationId,@Valid @RequestBody PartnerService.Rejection input,
                              HttpSession session,Authentication auth) {
        partners.decide(accounts.admin(auth,session),applicationId,input);
    }
}
