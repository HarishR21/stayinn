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
    record Due(UUID guestId,UUID bookingId) {}

    @Scheduled(cron="${stayinn.no-shows.cron:0 */5 * * * *}",zone="UTC")
    public void sweep() {
        var due=db.sql("""
            select guest_id,booking_id from booked_stay join booking on booking_id=id
            where state='CONFIRMED' and no_show_at<=? order by no_show_at,booking_id
            """).param(Timestamp.from(clock.instant())).query(Due.class).list();
        for(var item:due) {
            try { cancellation.noShow(item.guestId,item.bookingId); }
            catch(RuntimeException failure) { log.error("No-show processing failed for booking {}",item.bookingId,failure); }
        }
    }
}
