package com.stayinn.booking;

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
        var id=UUID.randomUUID();
        var hold=tx.execute(s->{
            var h=holds.lock(guest,booking);
            if(!holds.live(h)) return null;
            var time=now();
            db.sql("""
                insert into payment_attempt(id,booking_id,amount,status,created_at,updated_at)
                values (?,?,?,'STARTING',?,?)
                """).params(id,booking,h.total(),time,time).update();
            return h;
        });
        if(hold==null) throw new AuthFailure(409,"HOLD_CLOSED");
        String order;
        try { order=gateway.order(id,hold.total()); }
        catch(AuthFailure ex) {
            tx.executeWithoutResult(s->fail(id,guest,booking,"ORDER_FAILED"));
            throw ex;
        }
        boolean live=tx.execute(s->{
            var h=holds.lock(guest,booking);
            db.sql("update payment_attempt set order_id=?,status='OPEN',updated_at=? where id=?")
                .params(order,now(),id).update();
            return holds.live(h);
        });
        if(!live) throw new AuthFailure(409,"HOLD_CLOSED");
        return new CheckoutOrder(id,order,settings.key,RazorpayGateway.paise(hold.total()),hold.expiresAt());
    }

    private void fail(UUID id,UUID guest,UUID booking,String reason) {
        if(db.sql("""
            update payment_attempt set status='FAILED',failure=?,updated_at=?
            where id=? and status in ('OPEN','STARTING')
            """).params(reason,now(),id).update()==1)
            outbox.enqueue("PAYMENT_FAILED",booking,"Payment failed","Check My Trips for retry options.",List.of(guest));
    }
}
