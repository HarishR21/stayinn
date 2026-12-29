package com.stayinn.hotel;

import com.stayinn.auth.AccountService;
import com.stayinn.auth.AuthFailure;
import com.stayinn.hotel.CityService.*;
import com.stayinn.hotel.AmenityService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(value="/api/v1",produces="application/json")
@Tag(name="Catalog",description="Public lookup. Writes require an active Admin session and X-XSRF-TOKEN. Supply the current version for changes. Problem Details describe invalid fields (400), missing entries (404), duplicates and stale versions (409).")
public class CatalogController {
    private final CityService cities;
    private final AmenityService amenities;
    private final AccountService accounts;

    @GetMapping("/cities")
    @Operation(summary="API-CAT-01 Find active cities by partial name or state",
        description="Admin session required for ALL or INACTIVE. Includes valid Indian states and union territories. Zero-based pages, sizes 10, 25 or 50, name,asc or name,desc.")
    public CityPage listCities(@RequestParam(defaultValue="") String search,
                               @RequestParam(defaultValue="ACTIVE") String status,
                               @RequestParam(defaultValue="0") int page,
                               @RequestParam(defaultValue="10") int size,
                               @RequestParam(defaultValue="name,asc") String sort,
                               HttpServletRequest request,Authentication auth) {
        if (!status.equals("ACTIVE")) {
            if (auth==null || request.getSession(false)==null) throw new AuthFailure(401,"AUTHENTICATION_REQUIRED");
            accounts.admin(auth,request.getSession(false));
        }
        return cities.list(search,status,page,size,sort);
    }

    @PostMapping("/cities")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary="API-CAT-02 Admin creates an active Indian city")
    public City addCity(@Valid @RequestBody NewCity input,HttpSession session,Authentication auth) {
        return cities.create(accounts.admin(auth,session),input);
    }

    @PatchMapping("/cities/{cityId}")
    @Operation(summary="API-CAT-03 Admin edits a city or sets active to true to reactivate")
    public City editCity(@PathVariable UUID cityId,@Valid @RequestBody CityPatch input,
                         HttpSession session,Authentication auth) {
        return cities.edit(accounts.admin(auth,session),cityId,input);
    }

    @PostMapping("/cities/{cityId}/deactivate")
    @Operation(summary="API-CAT-04 Admin removes an eligible city from public lookup")
    public City deactivateCity(@PathVariable UUID cityId,@Valid @RequestBody CityVersion input,
                               HttpSession session,Authentication auth) {
        return cities.deactivate(accounts.admin(auth,session),cityId,input);
    }

    @GetMapping("/amenities")
    @Operation(summary="API-CAT-05 Find amenities by partial name, scope or applicability",
        description="scope is exact. appliesTo accepts HOTEL or ROOM_TYPE and includes BOTH. Zero-based pages, sizes 10, 25 or 50, name,asc or name,desc.")
    public AmenityPage listAmenities(@RequestParam(defaultValue="") String search,
                                     @RequestParam(defaultValue="") String scope,
                                     @RequestParam(defaultValue="") String appliesTo,
                                     @RequestParam(defaultValue="0") int page,
                                     @RequestParam(defaultValue="10") int size,
                                     @RequestParam(defaultValue="name,asc") String sort) {
        return amenities.list(search,scope,appliesTo,page,size,sort);
    }

    @PostMapping("/amenities")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary="API-CAT-06 Admin defines a unique amenity and its scope")
    public Amenity addAmenity(@Valid @RequestBody NewAmenity input,HttpSession session,Authentication auth) {
        return amenities.create(accounts.admin(auth,session),input);
    }

    @PatchMapping("/amenities/{amenityId}")
    @Operation(summary="API-CAT-07 Admin edits an amenity while preserving valid assignments")
    public Amenity editAmenity(@PathVariable UUID amenityId,@Valid @RequestBody AmenityPatch input,
                               HttpSession session,Authentication auth) {
        return amenities.edit(accounts.admin(auth,session),amenityId,input);
    }
}
