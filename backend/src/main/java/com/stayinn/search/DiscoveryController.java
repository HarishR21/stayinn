package com.stayinn.search;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/hotels/{hotelId}",produces="application/json")
@Tag(name="Discovery",description="Public, live stay information. Private or missing hotels return 404. No reservation or hold.")
@RequiredArgsConstructor
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class DiscoveryController {
    private final PublicHotel hotels;

    @GetMapping
    @Operation(summary="API-SRC-02 Read a published property")
    public PublicHotel.HotelPage publishedHotel(@PathVariable UUID hotelId) {
        return hotels.details(hotelId);
    }
}
