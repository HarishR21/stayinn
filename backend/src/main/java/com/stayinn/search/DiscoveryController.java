package com.stayinn.search;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.*;
import java.time.LocalDate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/hotels/{hotelId}",produces="application/json")
@Tag(name="Discovery",description="Public, live stay information. Private or missing hotels return 404. No reservation or hold.")
@RequiredArgsConstructor
public class DiscoveryController {
    private final PublicHotel hotels;
    private final StayOptions stays;

    @PostMapping(value="/quotes",consumes="application/json")
    @Operation(summary="API-SRC-04 Quote the exact ordered room types",
        description="Requires CSRF. Prices and quote IDs are provisional. Invalid input returns 400. "
            + "A selection that cannot be fulfilled returns 409 without substitution or reservation.")
    public StayOptions.StayQuote quoteStay(@PathVariable UUID hotelId,
        @jakarta.validation.Valid @RequestBody StayOptions.QuoteRequest request) {
        return stays.quote(hotelId,request);
    }

    @GetMapping("/availability")
    @Operation(summary="API-SRC-03 Live choices per room for the full stay",
        description="Use ordered room=adults,children pairs, optional repeated amenityIds and selected=1:typeUUID pairs. "
            + "Room numbers start at one. Only explicit choices can be retained. Checkout is exclusive.")
    public List<StayOptions.RoomChoices> stayOptions(@PathVariable UUID hotelId,@RequestParam LocalDate checkIn,
        @RequestParam LocalDate checkOut,@RequestParam String[] room,
        @RequestParam(required=false) List<UUID> amenityIds,@RequestParam(required=false) List<String> selected,
        HttpServletRequest request) {
        return stays.available(hotelId,checkIn,checkOut,request.getParameterValues("room"),amenityIds,selected);
    }

    @GetMapping("/reviews")
    @Operation(summary="API-REV-01 Published reviews, newest first, ten per zero-based page")
    public PublicHotel.ReviewPage publishedReviews(@PathVariable UUID hotelId,@RequestParam(defaultValue="0") int page) {
        return hotels.reviews(hotelId,page);
    }

    @GetMapping
    @Operation(summary="API-SRC-02 Read a published property")
    public PublicHotel.HotelPage publishedHotel(@PathVariable UUID hotelId) {
        return hotels.details(hotelId);
    }
}
