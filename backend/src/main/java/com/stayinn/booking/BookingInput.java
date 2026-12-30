package com.stayinn.booking;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.search.StayOptions.QuoteRequest;
import com.stayinn.auth.AuthFailure;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record BookingInput(@NotNull UUID hotelId,@Valid @NotNull QuoteRequest stay,@NotNull UUID quoteId,
    @NotBlank @Size(max=100) String primaryName,@NotNull @Pattern(regexp="[0-9]{10}") String mobile,
    List<@NotBlank @Size(max=100) String> occupants,@Size(max=500) String requests,
    @Size(max=32) String coupon,@NotNull Method method,@NotNull @AssertTrue Boolean consent) {
    public enum Method { PAY_AT_HOTEL, ZERO_DUE, ONLINE }
    public BookingInput {
        if (primaryName!=null) primaryName=primaryName.strip();
        if (occupants==null) occupants=List.of();
        if (coupon!=null) coupon=com.stayinn.coupon.CouponTerms.normalize(coupon);
    }
    @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }

    void validate() {
        long people=stay.rooms().stream().mapToLong(r->r.adults().longValue()+r.children().longValue()).sum();
        if (occupants.size()>=people || !Boolean.TRUE.equals(consent))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        if (method==Method.PAY_AT_HOTEL && stay.checkOut().isAfter(stay.checkIn().plusDays(3)))
            throw new AuthFailure(400,"DESK_NIGHTS");
    }
}
