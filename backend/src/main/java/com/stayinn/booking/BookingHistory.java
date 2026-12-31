package com.stayinn.booking;

import com.stayinn.notification.Outbox;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class BookingHistory {
    private final JdbcClient db;
    private final Outbox outbox;

    void guestMessage(UUID booking,String type,String subject,String body) {
        UUID guest=db.sql("select guest_id from booking where id=?").param(booking).query(UUID.class).single();
        outbox.enqueue(type,booking,subject,body,List.of(guest));
    }

    void deskNotification(UUID booking,boolean arrival) {
        String action=arrival?"Check-in":"Checkout";
        guestMessage(booking,arrival?"BOOKING_CHECKED_IN":"BOOKING_CHECKED_OUT",
            action+" complete",action+" is complete. View your stay in My Trips.");
    }

    @EventListener
    public void record(BookingService.Changed change) {
        boolean system=List.of("NO_SHOW","EXPIRED").contains(change.state());
        db.sql("""
            insert into booking_history(booking_id,version,occurred_at,actor_type,actor_id,previous_state,next_state,trigger_name)
            values (?,?,?,?,?,?,?,?)
            """).params(change.id(),change.version(),Timestamp.from(change.now()),system?"SYSTEM":"GUEST",
                system?null:change.guest(),change.previous(),change.state(),change.trigger()).update();
        if(change.state().equals("PENDING_PAYMENT")) return;
        if(change.trigger().equals("DATES_CHANGED")) {
            outbox.enqueue("BOOKING_CHANGED",change.id(),"StayInn dates changed",
                "New dates confirmed for "+change.reference()+".",List.of(change.guest(),change.owner()));
            return;
        }
        String status=change.state().replace('_',' ').toLowerCase(java.util.Locale.ROOT);
        outbox.enqueue("BOOKING_"+change.state(),change.id(),"StayInn booking "+status,
            "Booking "+change.reference()+" is now marked "+status+".",change.state().equals("EXPIRED")?List.of(change.guest()):List.of(change.guest(),change.owner()));
    }
}
