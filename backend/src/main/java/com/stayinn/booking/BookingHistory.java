package com.stayinn.booking;

import com.stayinn.notification.Outbox;
import java.sql.Timestamp;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class BookingHistory {
    private final JdbcClient db;
    private final Outbox outbox;

    @EventListener
    public void record(BookingService.Changed change) {
        boolean system=change.state().equals("NO_SHOW");
        db.sql("""
            insert into booking_history(booking_id,version,occurred_at,actor_type,actor_id,previous_state,next_state,trigger_name)
            values (?,?,?,?,?,?,?,?)
            """).params(change.id(),change.version(),Timestamp.from(change.now()),system?"SYSTEM":"GUEST",
                system?null:change.guest(),change.previous(),change.state(),change.trigger()).update();
        String status=change.state().replace('_',' ').toLowerCase(java.util.Locale.ROOT);
        outbox.enqueue("BOOKING_"+change.state(),change.id(),"StayInn booking "+status,
            "Booking "+change.reference()+" is now marked "+status+".",List.of(change.guest(),change.owner()));
    }
}
