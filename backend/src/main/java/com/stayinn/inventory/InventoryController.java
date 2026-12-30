package com.stayinn.inventory;

import com.stayinn.auth.*;
import com.stayinn.hotel.InventoryManagement;
import com.stayinn.inventory.PhysicalRooms.*;
import com.stayinn.inventory.RoomCatalog.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name="Inventory",description="Active Partner, own approved or suspended hotels. Send X-XSRF-TOKEN on writes and current hotel version except on release. Type metadata is JSON with ordered retained IDs or upload:N references. Validation 400, access 403, unavailable resource 404, stale version, duplicate or unsafe change 409, storage outage 503.")
public class InventoryController {
    private final SessionService sessions;
    private final InventoryManagement inventory;
    private final Availability availability;
    private final Maintenance maintenance;

    @GetMapping(value="/rooms/{roomId}/maintenance-blocks",produces="application/json")
    @Operation(summary="API-INV-08 Inspect maintenance intervals and release history")
    public List<Maintenance.BlockHistory> maintenanceHistory(@PathVariable UUID roomId,
        HttpSession session,Authentication auth) {
        return maintenance.history(actor(session,auth),roomId);
    }

    @PostMapping("/rooms/{roomId}/maintenance-blocks")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-INV-09 Schedule maintenance for an active room",
        description="Pass the calendar version, local start, exclusive end and 5–500 character reason. A 409 maintenance conflict includes dates and public booking references.")
    public void blockRoom(@PathVariable UUID roomId,@Valid @RequestBody Maintenance.BlockRequest request,
        HttpSession session,Authentication auth) {
        maintenance.block(actor(session,auth),roomId,request);
    }

    @PostMapping("/maintenance-blocks/{blockId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary="API-INV-10 Release remaining nights once by block ID, without a request body")
    public void releaseBlock(@PathVariable UUID blockId,HttpSession session,Authentication auth) {
        maintenance.release(actor(session,auth),blockId);
    }

    @GetMapping(value="/hotels/{hotelId}/availability-calendar",produces="application/json")
    @Operation(summary="API-INV-07 View 30 hotel-local nights with counts and starting rates")
    public Availability.AvailabilityCalendar availabilityCalendar(@PathVariable UUID hotelId,
        HttpSession session,Authentication auth) {
        return availability.calendar(actor(session,auth),hotelId);
    }

    private UUID actor(HttpSession session,Authentication auth) {
        var info=sessions.current(session,auth);
        if (!"ACTIVE".equals(info.status()) || !"PARTNER".equals(info.role())) throw new AuthFailure(403,"ACCESS_DENIED");
        return UUID.fromString(auth.getName());
    }

    @GetMapping(value="/hotels/{hotelId}/room-types",produces="application/json")
    @Operation(summary="API-INV-01 List managed types")
    public TypeList listRoomTypes(@PathVariable UUID hotelId,
        HttpSession session,Authentication auth) {
        return inventory.types(actor(session,auth),hotelId);
    }

    @PostMapping(value="/hotels/{hotelId}/room-types",consumes="multipart/form-data")
    @Operation(summary="API-INV-02 Add room type")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addRoomType(@PathVariable UUID hotelId,
        @Valid @RequestPart("metadata") TypeEdit metadata,
        @RequestPart(value="files",required=false) List<MultipartFile> files,
        HttpSession session,Authentication auth) {
        inventory.type(actor(session,auth),hotelId,null,metadata,files==null ? List.of() : files);
    }

    @PatchMapping(value="/room-types/{roomTypeId}",consumes="multipart/form-data")
    @Operation(summary="API-INV-03 Edit room type")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editRoomType(@PathVariable UUID roomTypeId,
        @Valid @RequestPart("metadata") TypeEdit metadata,
        @RequestPart(value="files",required=false) List<MultipartFile> files,
        HttpSession session,Authentication auth) {
        inventory.type(actor(session,auth),null,roomTypeId,metadata,files==null ? List.of() : files);
    }

    @GetMapping(value="/hotels/{hotelId}/rooms",produces="application/json")
    @Operation(summary="API-INV-04 List physical rooms")
    public RoomList listRooms(@PathVariable UUID hotelId,
        HttpSession session,Authentication auth) {
        return inventory.rooms(actor(session,auth),hotelId);
    }

    @PostMapping(value="/hotels/{hotelId}/rooms")
    @Operation(summary="API-INV-05 Add numbered room")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addRoom(@PathVariable UUID hotelId, @Valid @RequestBody RoomEdit edit,
        HttpSession session,Authentication auth) {
        inventory.room(actor(session,auth),hotelId,null,edit);
    }

    @PatchMapping(value="/rooms/{roomId}")
    @Operation(summary="API-INV-06 Update or transfer a room")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editRoom(@PathVariable UUID roomId, @Valid @RequestBody RoomEdit edit,
        HttpSession session,Authentication auth) {
        inventory.room(actor(session,auth),null,roomId,edit);
    }
}
