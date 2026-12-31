package com.stayinn.booking;

import com.stayinn.jobs.Work;
import com.stayinn.notification.Outbox;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
@Slf4j
public class Refunds {
    private final JdbcClient db;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final RazorpayGateway gateway;
    private final Outbox outbox;
    @org.springframework.beans.factory.annotation.Value("${stayinn.demo.enabled:false}")
    private boolean demoEnabled;

    private Timestamp now() { return Timestamp.from(clock.instant()); }

    void request(UUID booking,String payment,BigDecimal amount,String reason) {
        if(amount.signum()==0) return;
        var id=UUID.randomUUID();
        var time=now();
        int rows=db.sql("""
            insert into payment_refund(id,payment_id,amount,reason,status,created_at,updated_at,stay_version)
            select ?,p.payment_id,?,?,'REQUESTED',?,?,s.version from payment_receipt p
            join booked_stay s using(booking_id)
            where p.booking_id=? and p.payment_id=? and p.amount-p.committed>=?
            """).params(id,amount,reason,time,time,booking,payment,amount).update();
        if(rows!=1) throw new IllegalStateException("Missing source payment");
        notify(booking,id,amount,"INITIATED");
        // A demo receipt is never a provider credential. Settle it within this transaction.
        if(payment.equals("demo_pay_"+booking)) {
            if(!demoEnabled) throw new IllegalStateException("Demo payment outside local demo");
            db.sql("update payment_refund set status='PROCESSED',provider_id=?,updated_at=? where id=?")
                .params("demo_rfnd_"+id,now(),id).update();
            notify(booking,id,amount,"COMPLETED");
        }
    }

    private void notify(UUID booking,UUID refund,BigDecimal amount,String state) {
        var recipients=new ArrayList<>(db.sql("select guest_id from booking where id=?").param(booking).query(UUID.class).list());
        if(state.equals("FAILED")) recipients.addAll(db.sql("select id from account where role='ADMIN' and status='ACTIVE'")
            .query(UUID.class).list());
        outbox.enqueue("REFUND_"+state,booking,"Refund "+state.toLowerCase(Locale.ROOT),
            "Refund "+refund+" for INR "+amount.toPlainString()+" is "+state+".",recipients);
    }

    record Item(UUID id,UUID bookingId,String paymentId,BigDecimal amount,String status,String providerId) {}

    @Scheduled(cron="${stayinn.refunds.cron:*/5 * * * * *}",zone="UTC")
    public void submitNew() { dispatch(true,new Work()); }

    public void dispatch() { reconcile(new Work()); }
    public void reconcile(Work work) { dispatch(false,work); }

    private void dispatch(boolean initialOnly,Work work) {
        var items=db.sql("""
            select r.id,p.booking_id,r.payment_id,r.amount,r.status,r.provider_id from payment_refund r
            join payment_receipt p using(payment_id)
            where r.status='REQUESTED' or (not ? and r.status in ('SUBMITTING','PENDING','FAILED') and r.updated_at<=?)
            order by r.updated_at,r.id limit 30
            """).params(initialOnly,Timestamp.from(clock.instant().minusSeconds(300))).query(Item.class).list();
        for(var item:items) {
            try { send(item); work.processed(); }
            catch(RuntimeException ex) { work.failed(); log.warn("Refund reconciliation deferred for {}",item.id); }
        }
    }

    private void send(Item item) {
        if(item.paymentId.startsWith("demo_")) return;
        // Claim before HTTP. Reconcile first, then retry only a missing refund with the original key.
        boolean first=item.status.equals("REQUESTED");
        if(db.sql("""
            update payment_refund set status=case when status='REQUESTED' then 'SUBMITTING' else status end,
                updated_at=? where id=? and status=? and (status='REQUESTED' or updated_at<=?)
            """).params(now(),item.id,item.status,Timestamp.from(clock.instant().minusSeconds(300))).update()!=1) return;
        if(!first) {
            var existing=gateway.refunds(item.paymentId);
            if(!existing.isArray()) return;
            for(var result:existing) {
                if(item.id.toString().equals(result.path("receipt").asString(""))) {
                    apply(item,result);
                    return;
                }
            }
            if(item.providerId!=null) return;
            for(var result:existing) {
                boolean known=db.sql("""
                    select exists(select from payment_refund where payment_id=? and id::text=? and provider_id=?)
                    """).params(item.paymentId,result.path("receipt").asString(""),result.path("id").asString(""))
                    .query(Boolean.class).single();
                if(!known) return;
            }
        }
        try {
            apply(item,gateway.refund(item.paymentId,item.id,item.amount));
        } catch(RazorpayGateway.RefundRejected ex) {
            tx.executeWithoutResult(s->{
                int changed=db.sql("""
                    update payment_refund set status='FAILED',failure='REQUEST_REJECTED',updated_at=?
                    where id=? and status='SUBMITTING' and provider_id is null
                    """).params(now(),item.id).update();
                if(changed==1) notify(item.bookingId,item.id,item.amount,"FAILED");
            });
        }
    }

    private void apply(Item item,JsonNode result) {
        var provider=result.path("id").asString("");
        if(!provider.matches("rfnd_[A-Za-z0-9]+") || !item.paymentId.equals(result.path("payment_id").asString(""))
            || !item.id.toString().equals(result.path("receipt").asString(""))
            || !RazorpayGateway.matches(result,item.amount)) return;
        var status=switch(result.path("status").asString("")) {
            case "processed" -> "PROCESSED";
            case "failed" -> "FAILED";
            case "pending" -> "PENDING";
            default -> null;
        };
        if(status==null) return;
        tx.executeWithoutResult(s->{
            int changed=db.sql("""
                update payment_refund set provider_id=?,status=?,failure=?,updated_at=?
                where id=? and status<>'PROCESSED' and status<>? and (provider_id is null or provider_id=?)
                """).params(provider,status,status.equals("FAILED")?"PROVIDER_FAILED":null,now(),item.id,status,provider).update();
            if(changed==1 && !status.equals("PENDING")) notify(item.bookingId,item.id,item.amount,status.equals("FAILED")?"FAILED":"COMPLETED");
        });
    }
}
