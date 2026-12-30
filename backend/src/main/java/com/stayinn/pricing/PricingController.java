package com.stayinn.pricing;

import com.stayinn.auth.*;
import com.stayinn.pricing.NightlyRates.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/room-types/{roomTypeId}/price-overrides")
@RequiredArgsConstructor
@Tag(name="Pricing",description="Active owner of an approved or suspended hotel. Supply hotel-local dates with an exclusive end. Writes require CSRF, the preview version and rateVersion. Invalid input returns 400, unavailable types 404 and stale or unconfirmed changes 409.")
public class PricingController {
    private final NightlyRates rates;
    private final SessionService sessions;

    private UUID actor(HttpSession session,Authentication auth) {
        var info=sessions.current(session,auth);
        if (!"ACTIVE".equals(info.status()) || !"PARTNER".equals(info.role()))
            throw new AuthFailure(403,"ACCESS_DENIED");
        return UUID.fromString(auth.getName());
    }

    @GetMapping(produces="application/json")
    @Operation(summary="API-PRC-01 Preview the starting rate and its source for each night")
    public RatePreview previewRates(@PathVariable UUID roomTypeId,@RequestParam LocalDate startDate,
        @RequestParam LocalDate endDate,HttpSession session,Authentication auth) {
        return rates.preview(actor(session,auth),roomTypeId,startDate,endDate);
    }

    @PutMapping("/{startDate}/{endDate}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-PRC-02 Set one INR rate for the interval, confirming any replacements")
    public void setRates(@PathVariable UUID roomTypeId,@PathVariable LocalDate startDate,
        @PathVariable LocalDate endDate,@Valid @RequestBody RateEdit edit,HttpSession session,Authentication auth) {
        rates.set(actor(session,auth),roomTypeId,startDate,endDate,edit);
    }

    @DeleteMapping("/{startDate}/{endDate}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-PRC-03 Confirm removal and restore the current base rate")
    public void removeRates(@PathVariable UUID roomTypeId,@PathVariable LocalDate startDate,
        @PathVariable LocalDate endDate,@RequestParam long version,@RequestParam long rateVersion,
        @RequestParam boolean confirmed,HttpSession session,Authentication auth) {
        rates.remove(actor(session,auth),roomTypeId,startDate,endDate,version,rateVersion,confirmed);
    }
}
