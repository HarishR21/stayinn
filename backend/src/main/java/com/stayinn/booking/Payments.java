package com.stayinn.booking;

import com.stayinn.jobs.Work;
import com.stayinn.auth.AuthFailure;
import com.stayinn.notification.Outbox;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class Payments {
    private final DateMoves moves;
    private final Refunds refunds;
    private final PaymentHolds holds;
    private final RazorpayGateway gateway;
    private final RazorpaySettings settings;
    private final JdbcClient db;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Outbox outbox;

    public record CheckoutOrder(UUID attemptId,String orderId,String keyId,long amountPaise,Instant expiresAt) {}
    record Attempt(UUID id,UUID bookingId,UUID guestId,String orderId,BigDecimal amount,String status) {}

    private Timestamp now() { return Timestamp.from(clock.instant()); }

    public CheckoutOrder start(UUID guest,UUID booking) {
        return start(guest,booking,null);
    }

    private DateMoves.Charge charge(UUID guest,UUID booking,UUID move) {
        if(move!=null) {
            var top=moves.charge(guest,booking);
            return top!=null && move.equals(top.id())?top:null;
        }
        var h=holds.lock(guest,booking);
        return holds.live(h)?new DateMoves.Charge(null,h.expiresAt(),h.total()):null;
    }

    public CheckoutOrder start(UUID guest,UUID booking,UUID move) {
        var id=UUID.randomUUID();
        var hold=tx.execute(s->{
            var h=charge(guest,booking,move);
            if(h==null) return null;
            var time=now();
            db.sql("""
                insert into payment_attempt(id,booking_id,amount,status,created_at,updated_at,move_id,next_poll_at)
                values (?,?,?,'STARTING',?,?,?,?)
                """).params(id,booking,h.amount(),time,time,move,time).update();
            return h;
        });
        if(hold==null) throw new AuthFailure(409,"HOLD_CLOSED");
        String order;
        try { order=gateway.order(id,hold.amount()); }
        catch(AuthFailure ex) {
            tx.executeWithoutResult(s->fail(id,guest,booking,"ORDER_FAILED"));
            throw ex;
        }
        boolean live=tx.execute(s->{
            var h=charge(guest,booking,move);
            db.sql("update payment_attempt set order_id=?,status='OPEN',updated_at=? where id=?")
                .params(order,now(),id).update();
            return h!=null;
        });
        if(!live) throw new AuthFailure(409,"HOLD_CLOSED");
        return new CheckoutOrder(id,order,settings.key,RazorpayGateway.paise(hold.amount()),hold.expiresAt());
    }

    private UUID moveId(UUID attempt) {
        return db.sql("select move_id from payment_attempt where id=? and move_id is not null")
            .param(attempt).query(UUID.class).optional().orElse(null);
    }

    private void fail(UUID id,UUID guest,UUID booking,String reason) {
        var move=moveId(id);
        if(move!=null) holds.lock(guest,booking);
        if(db.sql("""
            update payment_attempt set status='FAILED',failure=?,updated_at=?
            where id=? and status in ('OPEN','STARTING')
            """).params(reason,now(),id).update()==1) {
            if(move!=null) moves.end(guest,booking,move,"FAILED");
            outbox.enqueue("PAYMENT_FAILED",booking,"Payment failed","Check My Trips for retry options.",List.of(guest));
        }
    }


    public record RefundDetail(UUID refundId,String paymentId,String providerId,String amount,String status,
                               String reason,String failure,Instant createdAt,Instant updatedAt) {}
    public record PaymentEntry(UUID attemptId,String orderId,String status,String amount,Instant createdAt,String failure,
                               String paymentId,Boolean applied,List<RefundDetail> refunds,
                               UUID refundId,String refundAmount,String refundStatus,String refundReason) {}
    record CollectionRow(UUID attemptId,String orderId,String status,String amount,Instant createdAt,String failure,
                         String paymentId,Boolean applied) {}

    @org.springframework.transaction.annotation.Transactional(readOnly=true,
        isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<PaymentEntry> history(UUID booking) {
        var rows=db.sql("""
            select a.id attempt_id,a.order_id,a.status,a.amount::text amount,a.created_at,a.failure,
                   p.payment_id,p.applied
            from payment_attempt a left join payment_receipt p on a.id=p.attempt_id
            where a.booking_id=? order by a.created_at desc,a.id desc
            """).param(booking).query(CollectionRow.class).list();
        var byPayment=new HashMap<String,List<RefundDetail>>();
        var details=db.sql("""
            select r.id refund_id,r.payment_id,r.provider_id,r.amount::text amount,r.status,r.reason,r.failure,
                   r.created_at,r.updated_at from payment_refund r join payment_receipt p using(payment_id)
            where p.booking_id=? order by r.created_at desc,r.id desc
            """).param(booking).query(RefundDetail.class).list();
        for(var detail:details) byPayment.computeIfAbsent(detail.paymentId,k->new ArrayList<>()).add(detail);
        return rows.stream().map(row->{
            var portions=byPayment.getOrDefault(row.paymentId,List.of());
            // Existing clients read the latest refund from the original scalar fields.
            var latest=portions.isEmpty()?null:portions.getFirst();
            return new PaymentEntry(row.attemptId,row.orderId,row.status,row.amount,row.createdAt,row.failure,
                row.paymentId,row.applied,portions,latest==null?null:latest.refundId,latest==null?null:latest.amount,
                latest==null?null:latest.status,latest==null?null:latest.reason);
        }).toList();
    }

    public record Evidence(@jakarta.validation.constraints.NotBlank String orderId,
        @jakarta.validation.constraints.Pattern(regexp="pay_[A-Za-z0-9]+") @jakarta.validation.constraints.NotNull String paymentId,
        @jakarta.validation.constraints.NotBlank String signature) {}

    private static final String ATTEMPTS="""
        select a.id,a.booking_id,b.guest_id,a.order_id,a.amount,a.status
        from payment_attempt a join booking b on a.booking_id=b.id
        """;

    public UUID verify(UUID guest,UUID id,Evidence evidence) {
        var a=db.sql(ATTEMPTS+" where a.id=? and b.guest_id=? and a.order_id is not null")
            .params(id,guest).query(Attempt.class).optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        if(!a.orderId.equals(evidence.orderId)) throw new AuthFailure(400,"PAYMENT_ORDER");
        gateway.verify(a.orderId,evidence.paymentId,evidence.signature);
        reconcile(a,evidence.paymentId);
        return a.bookingId;
    }

    boolean reconcile(Attempt a,String expected) {
        var results=gateway.payments(a.orderId);
        boolean allFailed=results.isArray() && !results.isEmpty();
        for(JsonNode result:results) {
            var payment=result.path("id").asString("");
            if(!payment.matches("pay_[A-Za-z0-9]+") || (expected!=null&&!expected.equals(payment))
                || !a.orderId.equals(result.path("order_id").asString("")) || !RazorpayGateway.matches(result,a.amount)) {
                allFailed=false;
                continue;
            }
            var status=result.path("status").asString("");
            if(!"failed".equals(status)) allFailed=false;
            if("captured".equals(status)) tx.executeWithoutResult(s->capture(a,payment));
            else if("failed".equals(status)) tx.executeWithoutResult(s->fail(a.id,a.guestId,a.bookingId,"PROVIDER_FAILED"));
        }
        return allFailed;
    }

    private void capture(Attempt a,String payment) {
        var h=holds.lock(a.guestId,a.bookingId);
        if(db.sql("select exists(select from payment_receipt where payment_id=?)")
            .param(payment).query(Boolean.class).single()) return;
        var move=moveId(a.id);
        boolean applied=move==null?holds.live(h) && holds.finish(h,"CONFIRMED"):
            moves.capture(a.guestId,a.bookingId,move,a.amount);
        db.sql("""
            insert into payment_receipt(payment_id,attempt_id,booking_id,amount,applied,received_at,stay_version)
            values (?,?,?,?,?,?,?)
            """).params(payment,a.id,a.bookingId,a.amount,applied,now(),move==null?1:h.version()+1).update();
        db.sql("update payment_attempt set status='CAPTURED',updated_at=?,failure=null where id=?")
            .params(now(),a.id).update();
        if(!applied) refunds.request(a.bookingId,payment,a.amount,"UNAPPLIED_CAPTURE");
        outbox.enqueue("PAYMENT_SUCCESS",a.bookingId,"Payment received","Payment received for "+h.reference()+".",List.of(a.guestId));
    }

    public void sweep() { poll(new Work()); }

    public void poll(Work work) {
        if(!settings.enabled()) return;
        // Claim a bounded batch without keeping a transaction open during provider calls.
        var started=clock.instant();
        var retryAt=Timestamp.from(started.truncatedTo(java.time.temporal.ChronoUnit.MINUTES).plusSeconds(300));
        var attempts=db.sql("""
            with due as (
                select id from payment_attempt where order_id is not null and status in ('OPEN','FAILED')
                and next_poll_at<=? order by next_poll_at,id limit 100 for update skip locked
            )
            update payment_attempt a set next_poll_at=? from due,booking b
            where a.id=due.id and b.id=a.booking_id
            returning a.id,a.booking_id,b.guest_id,a.order_id,a.amount,a.status
            """).params(Timestamp.from(started),retryAt).query(Attempt.class).list();
        for(var a:attempts) {
            try {
                // A signed callback remains verifiable even after automatic polling ends.
                if(reconcile(a,null) && "FAILED".equals(a.status))
                    db.sql("""
                        update payment_attempt set next_poll_at=null
                        where id=? and status='FAILED' and updated_at<=? and next_poll_at=?
                        """).params(a.id,Timestamp.from(started.minus(Duration.ofDays(1))),
                            retryAt).update();
                work.processed();
            }
            catch(RuntimeException ex) {
                work.failed();
                org.slf4j.LoggerFactory.getLogger(Payments.class).warn("Payment reconciliation deferred for {}",a.id);
            }
        }
    }
}
