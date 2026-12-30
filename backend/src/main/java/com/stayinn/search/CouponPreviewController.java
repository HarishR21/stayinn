package com.stayinn.search;

import com.stayinn.auth.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name="Guest coupons")
public class CouponPreviewController {
    private final SessionService sessions;
    private final StayOptions options;

    public record PreviewRequest(@NotNull UUID hotelId,@NotBlank String code,@Valid @NotNull StayOptions.QuoteRequest stay) {}

    @PostMapping(value="/api/v1/coupon-previews",produces="application/json")
    @Operation(summary="API-CPN-01 Preview one code against the selected stay",
        description="Active Guest and X-XSRF-TOKEN required. Returns current original and discounted quotes without holds. Problem Details for malformed selection (400), session (401), role or CSRF (403), hotel (404), COUPON_UNAVAILABLE or ROOMS_UNAVAILABLE (409).")
    public StayOptions.CouponPreview previewCoupon(@Valid @RequestBody PreviewRequest input,HttpSession session,Authentication auth) {
        var user=sessions.current(session,auth);
        if (!"GUEST".equals(user.role()) || !"ACTIVE".equals(user.status())) throw new AuthFailure(403,"ACCESS_DENIED");
        return options.preview(UUID.fromString(auth.getName()),input.hotelId,input.code,input.stay);
    }
}
