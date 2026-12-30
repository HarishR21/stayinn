package com.stayinn.booking;

import com.stayinn.auth.*;
import java.sql.Timestamp;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class BookingAccountGuard {
    private final JdbcClient db;
    private final Clock clock;

    @EventListener
    public void check(AccountService.Deactivating event) {
        if(db.sql("""
            select exists(select from booking b join booked_stay s on s.booking_id=b.id join hotel h on h.id=s.hotel_id
                where (b.guest_id=? or h.owner_id=?) and (s.state in ('CONFIRMED','CHECKED_IN')
                or (s.state='PENDING_PAYMENT' and s.expires_at>?)))
            """).params(event.account(),event.account(),Timestamp.from(clock.instant())).query(Boolean.class).single())
            throw new AuthFailure(409,"ACTIVE_BOOKINGS");
    }
}
