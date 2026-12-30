package com.stayinn.hotel;

import com.stayinn.notification.Outbox;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
@RequiredArgsConstructor
class HotelHistory {
    private final JdbcClient db;
    private final Clock clock;
    private final Outbox outbox;

    @EventListener
    @Transactional(propagation=Propagation.MANDATORY)
    public void record(HotelSubmission.Change change) {
        boolean submission=change.action().endsWith("SUBMITTED");
        String role=db.sql("select role from account where id=?").param(change.actor()).query(String.class).single();
        UUID owner=db.sql("""
            insert into hotel_history(hotel_id,version,actor_id,actor_type,occurred_at,action,from_status,to_status,reason,snapshot)
            select id,version,?,?,?,?,?,status,?,profile from hotel where id=?
            returning (select owner_id from hotel where id=hotel_history.hotel_id)
            """).params(change.actor(),role,Timestamp.from(clock.instant()),
                change.action(),change.from(),change.reason(),change.hotel()).query(UUID.class).single();
        if (Set.of("HOTEL_EDITED","INVENTORY_EDITED").contains(change.action())) return;
        var recipients=new ArrayList<UUID>();
        recipients.add(owner);
        if (submission) recipients.addAll(db.sql("select id from account where role='ADMIN' and status='ACTIVE'")
            .query(UUID.class).list());
        String subject="StayInn hotel "+change.action().substring(6).toLowerCase(Locale.ROOT);
        outbox.enqueue(change.action(),change.hotel(),subject,subject+". Sign in to review the listing. Reference "+
            change.hotel(),recipients);
    }
}
