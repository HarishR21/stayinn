package com.stayinn.jobs;

import com.stayinn.auth.AuthHistory;
import com.stayinn.booking.*;
import com.stayinn.inventory.InventoryPreparation;
import com.stayinn.jobs.JobRuns.*;
import com.stayinn.notification.DeliveryWorker;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class Sweeps {
    private final JobRuns runs;
    private final PaymentHolds holds;
    private final DateMoves moves;
    private final NoShows noShows;
    private final DeliveryWorker delivery;
    private final AuthHistory credentials;
    private final InventoryPreparation inventory;
    private final Payments payments;
    private final Refunds refunds;

    public RunResult run(Job job,Origin origin,UUID admin) {
        return runs.execute(job,origin,admin,work->{
            switch(job) {
                case PAYMENT_HOLDS -> holds.expireDue(null,work);
                case DATE_CHANGE_HOLDS -> moves.expireDue(null,work);
                case NO_SHOWS -> noShows.process(work);
                case NOTIFICATIONS -> delivery.dispatch(work);
                case AUTH_CLEANUP -> {
                    runs.recoverHistory();
                    work.processed(credentials.cleanup());
                }
                case INVENTORY -> inventory.prepare(origin==Origin.STARTUP,work);
                case RECONCILIATION -> {
                    try { payments.poll(work); }
                    finally { refunds.reconcile(work); }
                }
            }
        });
    }
}
