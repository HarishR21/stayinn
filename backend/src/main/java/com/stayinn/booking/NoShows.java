package com.stayinn.booking;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NoShows {
    private final JdbcClient db;
    private final Clock clock;
    private final Cancellation cancellation;
    private static final int BATCH=100;
    record Due(UUID guestId,UUID bookingId,Timestamp noShowAt) {}

    @Scheduled(cron="${stayinn.no-shows.cron:0 */5 * * * *}",zone="UTC")
    public void sweep() {
        var cutoff=Timestamp.from(clock.instant());
        Due cursor=null;
        // Completed stays leave the result set. Advance by the last key, even on failure.
        while(true) {
            var due=db.sql("""
                select guest_id,booking_id,no_show_at from booked_stay join booking on booking_id=id
                where state='CONFIRMED' and no_show_at<=:cutoff
                  and (cast(:afterTime as timestamptz) is null or (no_show_at,booking_id)>(:afterTime,:afterId))
                order by no_show_at,booking_id limit :batch
                """).param("cutoff",cutoff).param("batch",BATCH)
                .param("afterTime",cursor==null?null:cursor.noShowAt)
                .param("afterId",cursor==null?null:cursor.bookingId).query(Due.class).list();
            for(var item:due) {
                try { cancellation.noShow(item.guestId,item.bookingId); }
                catch(RuntimeException failure) { log.error("No-show processing failed for booking {}",item.bookingId,failure); }
            }
            if(due.size()<BATCH) return;
            cursor=due.getLast();
        }
    }
}
