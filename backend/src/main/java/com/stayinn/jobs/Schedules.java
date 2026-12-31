package com.stayinn.jobs;

import com.stayinn.jobs.JobRuns.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="stayinn.schedules.enabled",matchIfMissing=true)
@RequiredArgsConstructor
class Schedules {
    private final Sweeps sweeps;

    @EventListener(ApplicationReadyEvent.class)
    void startup() {
        for(Job job:Job.values()) sweeps.run(job,Origin.STARTUP,null);
    }

    @Scheduled(cron="${stayinn.holds.cron:*/30 * * * * *}",zone="UTC")
    void holds() { scheduled(Job.PAYMENT_HOLDS); }

    @Scheduled(cron="${stayinn.moves.cron:*/30 * * * * *}",zone="UTC")
    void moves() { scheduled(Job.DATE_CHANGE_HOLDS); }

    @Scheduled(cron="${stayinn.no-shows.cron:0 */5 * * * *}",zone="UTC")
    void noShows() { scheduled(Job.NO_SHOWS); }

    @Scheduled(cron="${stayinn.delivery.cron:*/10 * * * * *}",zone="UTC")
    void delivery() { scheduled(Job.NOTIFICATIONS); }

    @Scheduled(cron="${stayinn.cleanup.cron:0 0 * * * *}",zone="UTC")
    void cleanup() { scheduled(Job.AUTH_CLEANUP); }

    // Check for a date change each minute. The locked hotel advances once per local day.
    @Scheduled(cron="${stayinn.inventory.cron:0 * * * * *}",zone="UTC")
    void inventory() { scheduled(Job.INVENTORY); }

    @Scheduled(cron="${stayinn.payments.cron:0 */5 * * * *}",zone="UTC")
    void reconciliation() { scheduled(Job.RECONCILIATION); }

    private void scheduled(Job job) { sweeps.run(job,Origin.SCHEDULED,null); }
}
