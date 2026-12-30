package com.stayinn.hotel;

import com.stayinn.auth.*;
import com.stayinn.hotel.HotelReview.*;
import com.stayinn.hotel.HotelSubmission.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name="Hotels",description="Session required except published images. Send X-XSRF-TOKEN for writes. Multipart metadata is JSON. Image references are upload:N (zero-based files) or retained UUIDs. First hotel image is the cover. Problem Details include validation (400), missing or private resources (404), stale reviews (409) and storage errors (503).")
public class HotelController {
    private final SessionService sessions;
    private final AccountService accounts;
    private final HotelSubmission submissions;
    private final HotelReview review;
    private final HotelControls controls;
    private final PropertyImages images;

    private UUID partner(HttpSession session,Authentication auth) {
        var info=sessions.current(session,auth);
        if (!info.role().equals("PARTNER") || !info.status().equals("ACTIVE")) throw new AuthFailure(403,"ACCESS_DENIED");
        return UUID.fromString(auth.getName());
    }

    @PostMapping(value="/hotels",consumes="multipart/form-data",produces="application/json")
    @Operation(summary="API-HTL-01 Active Partner submits a complete hotel and its inventory")
    public ResponseEntity<Receipt> submitHotel(@Valid @RequestPart("metadata") Submission metadata,
        @RequestPart("files") List<MultipartFile> files,HttpSession session,Authentication auth) {
        var result=submissions.submit(partner(session,auth),null,metadata,files);
        return ResponseEntity.created(URI.create("/api/v1/hotel-submissions/"+result.hotelId())).body(result);
    }

    @GetMapping(value="/hotel-submissions",produces="application/json")
    @Operation(summary="API-HTL-02 Partner portfolio or Admin queue, newest first",
        description="Search hotel, business or city. Zero-based pages of 10, 25 or 50. Filter by status.")
    public Portfolio listHotels(@RequestParam(defaultValue="") String search,@RequestParam(defaultValue="") String status,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size,
        HttpSession session,Authentication auth) {
        var role=sessions.current(session,auth).role();
        return review.list(UUID.fromString(auth.getName()),role.equals("ADMIN"),search,status,page,size);
    }

    @GetMapping(value="/hotel-submissions/{hotelId}",produces="application/json")
    @Operation(summary="API-HTL-03 Owner or Admin inspects inventory, images and history")
    public HotelDetail hotelDetail(@PathVariable UUID hotelId,HttpSession session,Authentication auth) {
        var role=sessions.current(session,auth).role();
        return review.detail(UUID.fromString(auth.getName()),role.equals("ADMIN"),hotelId);
    }

    @PostMapping(value="/hotels/{hotelId}/resubmit",consumes="multipart/form-data",produces="application/json")
    @Operation(summary="API-HTL-04 Owner replaces a rejected revision, optionally retaining images")
    public Receipt resubmitHotel(@PathVariable UUID hotelId,@Valid @RequestPart("metadata") Submission metadata,
        @RequestPart(value="files",required=false) List<MultipartFile> files,HttpSession session,Authentication auth) {
        return submissions.submit(partner(session,auth),hotelId,metadata,files==null ? List.of() : files);
    }

    @PostMapping("/hotels/{hotelId}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-HTL-05 Admin approves the reviewed revision for an active owner")
    public void approveHotel(@PathVariable UUID hotelId,@Valid @RequestBody Decision decision,
        HttpSession session,Authentication auth) {
        review.decide(accounts.admin(auth,session),hotelId,decision.version(),null);
    }

    @PostMapping("/hotels/{hotelId}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-HTL-06 Admin rejects the reviewed revision with a reason")
    public void rejectHotel(@PathVariable UUID hotelId,@Valid @RequestBody Refusal decision,
        HttpSession session,Authentication auth) {
        review.decide(accounts.admin(auth,session),hotelId,decision.version(),decision.reason());
    }

    @PatchMapping(value="/hotels/{hotelId}",consumes="multipart/form-data")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-HTL-09 Owner updates description, amenities and the ordered hotel gallery")
    public void editHotel(@PathVariable UUID hotelId,@Valid @RequestPart("metadata") HotelControls.HotelPatch metadata,
        @RequestPart(value="files",required=false) List<MultipartFile> files,HttpSession session,Authentication auth) {
        controls.edit(partner(session,auth),hotelId,metadata,files==null ? List.of() : files);
    }

    @PostMapping("/hotels/{hotelId}/suspend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-HTL-07 Admin suspends a reviewed hotel with a reason")
    public void suspendHotel(@PathVariable UUID hotelId,@Valid @RequestBody HotelControls.Suspension suspension,
        HttpSession session,Authentication auth) {
        controls.suspend(accounts.admin(auth,session),hotelId,suspension);
    }

    @PostMapping("/hotels/{hotelId}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-HTL-08 Admin restores an eligible suspended hotel")
    public void reactivateHotel(@PathVariable UUID hotelId,@Valid @RequestBody HotelControls.Reactivation reactivation,
        HttpSession session,Authentication auth) {
        controls.reactivate(accounts.admin(auth,session),hotelId,reactivation);
    }

    @GetMapping(value="/images/{imageId}",produces={"image/jpeg","image/png","image/webp"})
    @Operation(summary="API-HTL-10 Published photograph or private owner and Admin preview")
    @ApiResponse(responseCode="200",description="Image bytes",content={
        @Content(mediaType="image/jpeg",schema=@Schema(type="string",format="binary")),
        @Content(mediaType="image/png",schema=@Schema(type="string",format="binary")),
        @Content(mediaType="image/webp",schema=@Schema(type="string",format="binary"))})
    public ResponseEntity<byte[]> hotelImage(@PathVariable UUID imageId,HttpServletRequest request,Authentication auth) {
        UUID caller=null;
        if (auth!=null && request.getSession(false)!=null) {
            sessions.current(request.getSession(false),auth);
            caller=UUID.fromString(auth.getName());
        }
        var content=images.read(imageId,caller);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.parseMediaType(content.mediaType())).body(content.bytes());
    }
}
