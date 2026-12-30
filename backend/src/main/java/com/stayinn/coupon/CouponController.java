package com.stayinn.coupon;

import com.stayinn.auth.AccountService;
import com.stayinn.coupon.CouponService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.annotation.JsonDeserialize;

@RestController
@RequestMapping(value="/api/v1/coupons",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Coupons",description="Active Admin session. Send X-XSRF-TOKEN on writes. INR and percent values are decimal strings. Validity starts inclusive and ends exclusive in UTC. Problem Details for invalid terms (400), authentication (401), permissions or CSRF (403), missing coupon (404), duplicates, stale versions or protected terms (409).")
public class CouponController {
    private final CouponService service;
    private final AccountService accounts;

    public record NewCoupon(@NotBlank String code,@NotNull CouponTerms terms,Boolean active) {}
    public record CouponEdit(@JsonDeserialize(converter=CouponTerms.ExactInteger.class) @NotNull @Positive Integer version,
                             @NotNull CouponTerms terms) {}
    public record CouponVersion(@JsonDeserialize(converter=CouponTerms.ExactInteger.class) @NotNull @Positive Integer version) {}

    @GetMapping
    @Operation(summary="API-CPN-02 List usage and terms by code", description="Status ALL, ACTIVE or INACTIVE. Zero-based pages of 10, 25 or 50.")
    public CouponPage listCoupons(@RequestParam(defaultValue="") String search,@RequestParam(defaultValue="ALL") String status,
                                  @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size,
                                  HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return service.list(search,status,page,size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary="API-CPN-03 Create a flat or capped percentage coupon",description="Code is immutable, 3–32 ASCII letters, digits, hyphens or underscores. Defaults to inactive.")
    public Coupon createCoupon(@Valid @RequestBody NewCoupon input,HttpSession session,Authentication auth) {
        return service.create(accounts.admin(auth,session),input.code,input.terms,Boolean.TRUE.equals(input.active));
    }

    @PatchMapping("/{couponId}")
    @Operation(summary="API-CPN-04 Replace terms at the current version",description="Omit optional terms to clear them. Only dates and limits may change after first use.")
    public Coupon editCoupon(@PathVariable UUID couponId,@Valid @RequestBody CouponEdit input,HttpSession session,Authentication auth) {
        return service.edit(accounts.admin(auth,session),couponId,input.version,input.terms);
    }

    @PostMapping("/{couponId}/activate")
    @Operation(summary="API-CPN-05 Enable new applications during validity")
    public Coupon activateCoupon(@PathVariable UUID couponId,@Valid @RequestBody CouponVersion input,HttpSession session,Authentication auth) {
        return service.activate(accounts.admin(auth,session),couponId,input.version,true);
    }

    @PostMapping("/{couponId}/deactivate")
    @Operation(summary="API-CPN-06 Stop new applications without affecting accepted terms")
    public Coupon deactivateCoupon(@PathVariable UUID couponId,@Valid @RequestBody CouponVersion input,HttpSession session,Authentication auth) {
        return service.activate(accounts.admin(auth,session),couponId,input.version,false);
    }
}
