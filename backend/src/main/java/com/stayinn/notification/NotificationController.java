package com.stayinn.notification;

import com.stayinn.auth.SessionService;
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

    @GetMapping
    @Operation(summary="API-NTF-01 List your notifications and total unread count",
        description="Poll every 30 seconds. Zero-based pages of 10, 25 or 50. Only deliveredAt,desc is supported. Invalid parameters return 400.")
    public Inbox.InboxPage notifications(@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="10") int size,@RequestParam(defaultValue="deliveredAt,desc") String sort,
            Authentication auth,HttpSession session) {
        var member=sessions.current(session,auth);
        return inbox.list(UUID.fromString(auth.getName()),member.role(),page,size,sort);
    }

    @PostMapping("/{notificationId}/mark-read")
    @Operation(summary="API-NTF-02 Mark one notification read",description="Repeated reads retain the first timestamp. Unknown or unowned messages return 404.")
    public Inbox.ReadResult markRead(@PathVariable UUID notificationId,Authentication auth,HttpSession session) {
        sessions.current(session,auth);
        return inbox.mark(UUID.fromString(auth.getName()),notificationId);
    }

    @PostMapping("/mark-all-read")
    @Operation(summary="API-NTF-03 Mark all your messages read and return remaining unread count")
    public Inbox.ReadResult markAllRead(Authentication auth,HttpSession session) {
        sessions.current(session,auth);
        return inbox.mark(UUID.fromString(auth.getName()),null);
    }
}
