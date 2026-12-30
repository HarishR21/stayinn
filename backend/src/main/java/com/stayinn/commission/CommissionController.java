package com.stayinn.commission;

import com.stayinn.auth.AccountService;
import com.stayinn.commission.Commissions.HotelCommission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.util.StdConverter;

@RestController
@RequestMapping(value="/api/v1/hotels/{hotelId}/commission",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Commission",description="Active Admin session required. Send X-XSRF-TOKEN on PUT. Problem Details for invalid fields (400), missing session (401), role or CSRF (403), missing hotel (404) and stale version (409).")
public class CommissionController {
    private final AccountService accounts;
    private final Commissions commissions;

    public static class Revision extends StdConverter<Object,Integer> {
        @Override public Integer convert(Object value) {
            if (value instanceof Integer revision) return revision;
            throw new IllegalArgumentException("Expected an integer version");
        }
    }

    public static class Percentage extends StdConverter<Object,String> {
        @Override public String convert(Object value) {
            if (value instanceof String rate) return rate;
            throw new IllegalArgumentException("Expected a decimal string");
        }
    }

    public record CommissionEdit(@NotNull @PositiveOrZero @JsonDeserialize(converter=Revision.class) Integer version,
                                 @NotBlank @Size(max=6) @JsonDeserialize(converter=Percentage.class) String rate) {}

    @GetMapping
    @Operation(summary="API-COM-01 Read current hotel commission and newest changes first")
    public HotelCommission getCommission(@PathVariable UUID hotelId,HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return commissions.read(hotelId);
    }

    @PutMapping
    @Operation(summary="API-COM-02 Set commission for new bookings",
        description="Supply the current commission version and a decimal percentage string from 0 to 100 with at most two decimal places. Returns the current rate, version and history. Existing bookings retain their original rate.")
    public HotelCommission updateCommission(@PathVariable UUID hotelId,@Valid @RequestBody CommissionEdit input,
                                             HttpSession session,Authentication auth) {
        return commissions.change(accounts.admin(auth,session),hotelId,input.version(),input.rate());
    }
}
