package com.stayinn.booking;

import com.stayinn.auth.*;
import com.stayinn.review.Reviews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Bookings",description="Active Guest session required. Send X-XSRF-TOKEN on POST. Problem Details for invalid input (400), session (401), role or CSRF (403), unavailable or unowned ID (404) and conflicts (409). Monetary values are INR strings.")
public class BookingController {
    private final SessionService sessions;
    private final BookingService bookings;
    private final Payments payments;
    private final PaymentHolds holds;
    private final Trips trips;
    private final MovePreviews movePreviews;
    private final DateMoves moves;
    private final Cancellation cancellation;
    private final Reviews reviews;

    @PostMapping("/bookings/{bookingId}/reviews")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    @Operation(summary="API-REV-02 Publish one permanent review of your checked-out stay",
        description="Integer 1 to 5 and optional text up to 1000 characters. Returns 409 for other states or a duplicate.")
    public void publishReview(@PathVariable UUID bookingId,@Valid @RequestBody Reviews.ReviewInput input,
                              HttpSession session,Authentication auth) {
        reviews.publish(guest(session,auth),bookingId,input);
    }

    public record NewArrival(@jakarta.validation.constraints.NotNull java.time.LocalDate arrival) {}
    public record AcceptMove(@jakarta.validation.constraints.NotNull UUID previewId,
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.AssertTrue Boolean consent) {}

    @PostMapping("/bookings/{bookingId}/date-change-previews")
    @Operation(summary="API-CHG-01 Reprice the original rooms for a new arrival and unchanged duration")
    public MovePreviews.MovePreview previewMove(@PathVariable UUID bookingId,@Valid @RequestBody NewArrival input,
                                                HttpSession session,Authentication auth) {
        return movePreviews.preview(guest(session,auth),bookingId,input.arrival());
    }

    @PostMapping("/bookings/{bookingId}/change-dates")
    @Operation(summary="API-CHG-02 Confirm the exact move or reserve additional nights for a top-up")
    public Trips.Trip changeDates(@PathVariable UUID bookingId,@Valid @RequestBody AcceptMove input,
                                  HttpSession session,Authentication auth) {
        var user=guest(session,auth);
        moves.confirm(user,bookingId,input.previewId());
        return trips.detail(user,bookingId);
    }

    @PostMapping("/bookings/{bookingId}/change-dates/{moveId}/abandon")
    @Operation(summary="API-CHG-02 Abandon only this proposed move and keep the confirmed dates")
    public Trips.Trip abandonMove(@PathVariable UUID bookingId,@PathVariable UUID moveId,
                                  HttpSession session,Authentication auth) {
        var user=guest(session,auth);
        moves.abandon(user,bookingId,moveId);
        return trips.detail(user,bookingId);
    }

    public record CancelStay(@jakarta.validation.constraints.NotNull UUID previewId,
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.AssertTrue Boolean consent) {}

    @GetMapping("/bookings/{bookingId}/cancellation-preview")
    @Operation(summary="API-CAN-01 Preview whole-stay cancellation",description="Returns the locked charge, collected funds, committed refunds, latest-first refund portions and outstanding debt. Valid for five minutes subject to the arrival cutoff and unchanged settlement.")
    public Cancellation.Preview previewCancellation(@PathVariable UUID bookingId,HttpSession session,Authentication auth,
                                                     jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return cancellation.preview(guest(session,auth),bookingId);
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    @Operation(summary="API-CAN-02 Accept an exact cancellation preview",description="Send previewId and consent=true. A change in receipt allocation, balance or charge requires fresh consent. Replaying a successful cancellation returns the same trip.")
    public Trips.Trip cancelBooking(@PathVariable UUID bookingId,@Valid @RequestBody CancelStay input,
                                    HttpSession session,Authentication auth) {
        var guest=guest(session,auth);
        cancellation.cancel(guest,bookingId,input.previewId);
        return trips.detail(guest,bookingId);
    }


    @PostMapping("/bookings/{bookingId}/payment-attempts")
    @Operation(summary="API-PAY-01 Start a Razorpay test order for an unexpired owned hold")
    public Payments.CheckoutOrder startPayment(@PathVariable UUID bookingId,@RequestParam(required=false) UUID moveId,HttpSession session,Authentication auth) {
        return payments.start(guest(session,auth),bookingId,moveId);
    }

    @PostMapping("/payment-attempts/{attemptId}/verify")
    @Operation(summary="API-PAY-02 Verify signed checkout evidence and fetch provider capture status")
    public Trips.Trip verifyPayment(@PathVariable UUID attemptId,@Valid @RequestBody Payments.Evidence evidence,
                                    HttpSession session,Authentication auth) {
        var guest=guest(session,auth);
        return trips.detail(guest,payments.verify(guest,attemptId,evidence));
    }

    @GetMapping("/bookings/{bookingId}/payments")
    @Operation(summary="API-PAY-03 Read own payment attempts and linked refunds",description="Each receipt includes all refund obligations newest first. The scalar refund fields describe the latest one. Failed obligations remain committed.")
    public java.util.List<Payments.PaymentEntry> paymentHistory(@PathVariable UUID bookingId,HttpSession session,Authentication auth) {
        trips.detail(guest(session,auth),bookingId);
        return payments.history(bookingId);
    }

    private UUID guest(HttpSession session,Authentication auth) {
        var user=sessions.current(session,auth);
        if(!"GUEST".equals(user.role())||!"ACTIVE".equals(user.status())) throw new AuthFailure(403,"ACCESS_DENIED");
        var guest=UUID.fromString(auth.getName());
        holds.expireDue(guest);
        moves.expireDue(guest);
        return guest;
    }

    @PostMapping("/bookings")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    @Operation(summary="API-BKG-01 Confirm an accepted selection",description="Send the quote ID, ordered rooms, guest details and consent. ONLINE holds for ten minutes, PAY_AT_HOTEL up to three nights or ZERO_DUE. Retry unchanged with the same UUID. Changed prices, overlap, lost capacity or conflicting key return 409.")
    public Trips.Trip createBooking(@RequestHeader("Idempotency-Key") UUID key,@Valid @RequestBody BookingInput input,
                                    HttpSession session,Authentication auth) {
        var guest=guest(session,auth);
        return trips.detail(guest,bookings.create(guest,key,input));
    }

    @GetMapping("/bookings")
    @Operation(summary="API-BKG-02 List own trips",description="Zero-based pages of ten. PENDING, UPCOMING, ACTIVE, PAST or OTHERS. A specific booking state overrides the group.")
    public Trips.TripPage listBookings(@RequestParam(defaultValue="UPCOMING") String group,
        @RequestParam(defaultValue="") String state,@RequestParam(defaultValue="0") int page,HttpSession session,Authentication auth) {
        return trips.list(guest(session,auth),group,state,page);
    }

    @GetMapping("/bookings/{bookingId}")
    @Operation(summary="API-BKG-03 Read own accepted prices, balance and cancellation eligibility")
    public Trips.Trip getBooking(@PathVariable UUID bookingId,HttpSession session,Authentication auth) {
        return trips.detail(guest(session,auth),bookingId);
    }
}
