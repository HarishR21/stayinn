package com.stayinn.search;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name="Search")
public class SearchController {
    private final HotelSearch hotels;

    @GetMapping(value="/api/v1/hotels",produces="application/json")
    @Operation(summary="API-SRC-01 Find available hotels and recommended rooms",
        description="Public. Supply an active city, 1–30 nights and 1–4 occupied rooms with at least one adult overall. "
            + "Use inclusive INR limits on the stay including GST before coupons. Rating minimums are 3, 3.5, 4 or 4.5. "
            + "Sort by totalPrice or rating with ,asc or ,desc. Zero-based pages of ten. Invalid searches return 400. No hold.")
    public HotelSearch.SearchPage searchHotels(@RequestParam UUID cityId,@RequestParam LocalDate checkIn,
        @RequestParam LocalDate checkOut,
        @Parameter(description="Repeat in room order, e.g. room=2,0&room=0,1 (adults,children)")
        @RequestParam String[] room,
        @RequestParam(required=false) String minPrice,@RequestParam(required=false) String maxPrice,
        @RequestParam(required=false) String minRating,@RequestParam(required=false) List<UUID> amenityIds,
        @RequestParam(defaultValue="totalPrice,asc") String sort,@RequestParam(defaultValue="0") int page,
        HttpServletRequest request) {
        // Spring splits a single array parameter on commas. Preserve each original room pair.
        return hotels.search(Criteria.parse(cityId,checkIn,checkOut,request.getParameterValues("room"),
            minPrice,maxPrice,minRating,amenityIds==null ? List.of() : amenityIds,sort,page));
    }
}
