package com.stayinn.frontdesk;

import com.stayinn.auth.*;
import com.stayinn.booking.Arrivals;
import com.stayinn.booking.Departures;
import com.stayinn.booking.DepartureSettlement;
import com.stayinn.inventory.ArrivalRooms;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1",produces="application/json")
@RequiredArgsConstructor
@Tag(name="FrontDesk",description="Active Partner and selected owned hotel required. Send X-XSRF-TOKEN on POST. Money is INR with two decimals. Reload after a conflict or uncertain result.")
public class DeskController {
    private final SessionService sessions;
    private final DeskQueries queries;
    private final Arrivals arrivals;
    private final Departures departures;

    @GetMapping("/bookings/{bookingId}/check-out-preview")
    @Operation(summary="API-DSK-05 Preview all unused nights with locked discounts and GST for five minutes")
    public DepartureSettlement.DeparturePreview checkOutPreview(@PathVariable UUID bookingId,@RequestParam UUID hotelId,
        HttpSession session,Authentication auth) {
        return departures.preview(partner(session,auth),hotelId,bookingId);
    }

    @PostMapping("/bookings/{bookingId}/check-out")
    @Operation(summary="API-DSK-06 End occupancy and release unused nights",
        description="Send previewId and refundUnused. Include manualRefund only for a full Pay at Hotel refund. A changed decision basis requires a fresh preview.")
    public Departures.DepartureResult checkOut(@PathVariable UUID bookingId,@RequestParam UUID hotelId,
        @Valid @RequestBody Departures.CheckOut input,HttpSession session,Authentication auth) {
        return departures.complete(partner(session,auth),hotelId,bookingId,input);
    }

    private UUID partner(HttpSession session,Authentication auth) {
        var user=sessions.current(session,auth);
        if(!"PARTNER".equals(user.role()) || !"ACTIVE".equals(user.status()))
            throw new AuthFailure(403,"ACCESS_DENIED");
        return UUID.fromString(auth.getName());
    }

    @GetMapping("/hotels/{hotelId}/occupancy")
    @Operation(summary="API-DSK-07 Current physical rooms and checked-in occupants at an owned hotel")
    public List<DeskQueries.OccupancyRoom> roomOccupancy(@PathVariable UUID hotelId,HttpSession session,Authentication auth) {
        return queries.occupancy(partner(session,auth),hotelId);
    }

    @GetMapping("/hotels/{hotelId}/front-desk")
    @Operation(summary="API-DSK-01 List a hotel queue with filtered counts. Zero-based pages of ten.",
        description="NO_SHOWS includes settled and outstanding arrivals, newest first. Refund totals here cover only no-show obligations. Only unpaid retained debts can be collected.")
    public DeskQueries.DeskPage frontDesk(@PathVariable UUID hotelId,
        @RequestParam(defaultValue="ARRIVALS") DeskQueries.Queue queue,@RequestParam(defaultValue="") String search,
        @RequestParam(defaultValue="0") int page,HttpSession session,Authentication auth) {
        return queries.list(partner(session,auth),hotelId,queue,search,page);
    }

    @GetMapping("/bookings/{bookingId}/room-options")
    @Operation(summary="API-DSK-02 Suggest numbers given an ordered prefix of selected physical room IDs")
    public List<ArrivalRooms.RoomChoice> roomOptions(@PathVariable UUID bookingId,@RequestParam UUID hotelId,
        @RequestParam(required=false) List<UUID> selected,HttpSession session,Authentication auth) {
        return arrivals.options(partner(session,auth),hotelId,bookingId,selected==null?List.of():selected);
    }

    @PostMapping("/bookings/{bookingId}/desk-payments")
    @Operation(summary="API-DSK-03 Record a full retained cancellation or no-show debt once")
    public Arrivals.DeskResult deskPayment(@PathVariable UUID bookingId,@RequestParam UUID hotelId,
        @RequestParam int version,@Valid @RequestBody Arrivals.DeskPayment payment,HttpSession session,Authentication auth) {
        return arrivals.debt(partner(session,auth),hotelId,bookingId,version,payment);
    }

    @PostMapping("/bookings/{bookingId}/check-in")
    @Operation(summary="API-DSK-04 Confirm every assignment and full receipt together from noon until before 23:59 local")
    public Arrivals.DeskResult checkIn(@PathVariable UUID bookingId,@RequestParam UUID hotelId,
        @Valid @RequestBody Arrivals.CheckIn input,HttpSession session,Authentication auth) {
        return arrivals.checkIn(partner(session,auth),hotelId,bookingId,input);
    }
}
