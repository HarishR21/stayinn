package com.stayinn.booking;

import com.stayinn.auth.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/bookings",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Bookings",description="Active Guest session required. Send X-XSRF-TOKEN on POST. Problem Details for invalid input (400), session (401), role or CSRF (403), unavailable or unowned ID (404) and conflicts (409). Monetary values are INR strings.")
public class BookingController {
    private final SessionService sessions;
    private final BookingService bookings;
    private final Trips trips;

    private UUID guest(HttpSession session,Authentication auth) {
        var user=sessions.current(session,auth);
        if(!"GUEST".equals(user.role())||!"ACTIVE".equals(user.status())) throw new AuthFailure(403,"ACCESS_DENIED");
        return UUID.fromString(auth.getName());
    }

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    @Operation(summary="API-BKG-01 Confirm an accepted selection",description="Send the quote ID, ordered rooms, guest details and consent. PAY_AT_HOTEL up to three nights or ZERO_DUE. Retry unchanged with the same UUID. Changed prices, overlap, lost capacity or conflicting key return 409.")
    public Trips.Trip createBooking(@RequestHeader("Idempotency-Key") UUID key,@Valid @RequestBody BookingInput input,
                                    HttpSession session,Authentication auth) {
        var guest=guest(session,auth);
        return trips.detail(guest,bookings.create(guest,key,input));
    }

    @GetMapping
    @Operation(summary="API-BKG-02 List own trips",description="Zero-based pages of ten. PENDING, UPCOMING, ACTIVE, PAST or OTHERS. A specific booking state overrides the group.")
    public Trips.TripPage listBookings(@RequestParam(defaultValue="UPCOMING") String group,
        @RequestParam(defaultValue="") String state,@RequestParam(defaultValue="0") int page,HttpSession session,Authentication auth) {
        return trips.list(guest(session,auth),group,state,page);
    }

    @GetMapping("/{bookingId}")
    @Operation(summary="API-BKG-03 Read own accepted prices, balance and cancellation eligibility")
    public Trips.Trip getBooking(@PathVariable UUID bookingId,HttpSession session,Authentication auth) {
        return trips.detail(guest(session,auth),bookingId);
    }
}
