package com.stayinn.notification;

import com.stayinn.auth.SessionService;
import com.stayinn.auth.AuthFailure;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/notifications",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Notifications",description="Active members only. Session required (401), restricted accounts denied (403). Read actions require CSRF and retain all entries.")
public class NotificationController {
    private final Inbox inbox;
    private final SessionService sessions;

    // Omission means the whole account. Never treat an empty hotel filter as global.
    private UUID scope(String hotelId) {
        if (hotelId==null) return null;
        try { return UUID.fromString(hotelId); }
        catch (IllegalArgumentException invalid) { throw new AuthFailure(400,"VALIDATION_FAILED"); }
    }

    @GetMapping
    @Operation(summary="API-NTF-01 List your notifications and total unread count",
        description="Optional hotelId scopes the list, counts and read actions to an owned Partner hotel. Poll every 30 seconds. Zero-based pages of 10, 25 or 50. Only deliveredAt,desc is supported. Invalid parameters return 400.")
    public Inbox.InboxPage notifications(@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="10") int size,@RequestParam(defaultValue="deliveredAt,desc") String sort,
            @RequestParam(required=false) String hotelId,Authentication auth,HttpSession session) {
        var member=sessions.current(session,auth);
        return inbox.list(UUID.fromString(auth.getName()),member.role(),page,size,sort,scope(hotelId));
    }

    @PostMapping("/{notificationId}/mark-read")
    @Operation(summary="API-NTF-02 Mark one notification read",description="Repeated reads retain the first timestamp. Unknown or unowned messages return 404.")
    public Inbox.ReadResult markRead(@PathVariable UUID notificationId,@RequestParam(required=false) String hotelId,Authentication auth,HttpSession session) {
        var member=sessions.current(session,auth);
        return inbox.mark(UUID.fromString(auth.getName()),member.role(),notificationId,scope(hotelId));
    }

    @PostMapping("/mark-all-read")
    @Operation(summary="API-NTF-03 Mark all your messages read and return remaining unread count")
    public Inbox.ReadResult markAllRead(@RequestParam(required=false) String hotelId,Authentication auth,HttpSession session) {
        var member=sessions.current(session,auth);
        return inbox.mark(UUID.fromString(auth.getName()),member.role(),null,scope(hotelId));
    }
}
