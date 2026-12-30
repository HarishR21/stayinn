package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class Cancellation {
    private final JdbcClient db;
    private final Clock clock;
    private final DateMoves moves;
    private final Refunds refunds;
    private final PaymentHolds holds;
    private final BookingInventory inventory;
    private final ApplicationEventPublisher events;
    private final tools.jackson.databind.ObjectMapper json;

    record Stay(UUID bookingId,UUID guestId,UUID hotelId,UUID ownerId,String reference,String state,int version,
                LocalDate arrival,String zone,Instant noShowAt,BigDecimal firstTotal,BigDecimal firstNet,
                BigDecimal commissionRate,BigDecimal due) {}
    public record RefundPortion(String paymentId,String amount) {}
    public record Preview(UUID previewId,Instant expiresAt,String retained,String refund,String amountDue,
                          String collected,String previouslyCommitted,List<RefundPortion> portions) {}

    private String snapshot(PaidBalance balance,Amounts amounts) {
        return json.writeValueAsString(Map.of("sources",balance.sources(),"amounts",amounts));
    }
    record Amounts(BigDecimal retained,BigDecimal net,BigDecimal due,BigDecimal refund) {}

    static Amounts calculate(Instant now,Instant noon,BigDecimal first,BigDecimal firstNet,BigDecimal paid) {
        var zero=BigDecimal.ZERO.setScale(2);
        boolean late=!now.isBefore(noon.minus(Duration.ofHours(24)));
        var charge=late?first:zero;
        return new Amounts(charge,late?firstNet:zero,charge.subtract(paid).max(zero),paid.subtract(charge).max(zero));
    }

    @Transactional
    public void cancel(UUID guest,UUID id,UUID token) {
        var stay=lock(guest,id);
        if(stay.state.equals("CANCELLED") && db.sql("""
            select exists(select from cancellation_preview where id=? and booking_id=? and accepted_at is not null)
            """).params(token,id).query(Boolean.class).single()) return;
        var balance=PaidBalance.lock(db,id);
        var now=clock.instant();
        var amounts=assess(stay,now,balance.available());
        int valid=db.sql("""
            update cancellation_preview set accepted_at=? where id=? and booking_id=? and version=?
                and expires_at>? and retained=? and due=? and settlement=cast(? as jsonb) and accepted_at is null
            """).params(Timestamp.from(now),token,id,stay.version,Timestamp.from(now),amounts.retained,stay.due,snapshot(balance,amounts)).update();
        if(valid!=1) throw new AuthFailure(409,"PREVIEW_STALE");
        if(stay.state.equals("PENDING_PAYMENT")) {
            holds.finish(holds.lock(guest,id),"CANCELLED");
            return;
        }
        finish(stay,amounts,balance,now,false);
    }

    private void finish(Stay stay,Amounts amounts,PaidBalance balance,Instant now,boolean missed) {
        moves.end(stay.guestId,stay.bookingId,null,"CANCELLED");
        inventory.release(stay.bookingId,stay.hotelId,now,missed);
        var commission=Settlement.commission(amounts.net,stay.commissionRate);
        String state=missed?"NO_SHOW":"CANCELLED";
        db.sql("""
            update booked_stay set state=?,version=version+1,retained_net=?,commission=?,payout=?,due=?,retained_charge=?
            where booking_id=?
            """).params(state,amounts.net,commission,amounts.net.subtract(commission),amounts.due,amounts.retained,stay.bookingId).update();
        for(var portion:balance.allocate(amounts.refund))
            refunds.request(stay.bookingId,portion.paymentId,new BigDecimal(portion.amount),state);
        events.publishEvent(new BookingService.Changed(stay.bookingId,stay.guestId,stay.ownerId,stay.reference,
            stay.version+1,stay.state,state,missed?"ARRIVAL_CUTOFF":"GUEST_CANCEL",now));
    }

    @Transactional
    public void noShow(UUID guest,UUID id) {
        var stay=lock(guest,id);
        var now=clock.instant();
        if(!stay.state.equals("CONFIRMED") || now.isBefore(stay.noShowAt)) return;
        var zero=BigDecimal.ZERO.setScale(2);
        var balance=PaidBalance.lock(db,id);
        var paid=balance.available();
        finish(stay,new Amounts(stay.firstTotal,stay.firstNet,stay.firstTotal.subtract(paid).max(zero),
            paid.subtract(stay.firstTotal).max(zero)),balance,now,true);
    }

    private Stay lock(UUID guest,UUID id) {
        return db.sql("""
            select s.booking_id,b.guest_id,s.hotel_id,h.owner_id,b.reference,s.state,s.version,s.arrival,
                s.zone,s.no_show_at,s.first_total,s.first_net,s.commission_rate,s.due
            from booked_stay s join booking b on s.booking_id=b.id join hotel h on h.id=s.hotel_id
            where s.booking_id=? and b.guest_id=? for update of s
            """).params(id,guest).query(Stay.class).optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
    }

    private Amounts assess(Stay stay,Instant now,BigDecimal paid) {
        if(stay.state.equals("PENDING_PAYMENT")) {
            var zero=BigDecimal.ZERO.setScale(2);
            return new Amounts(zero,zero,zero,zero);
        }
        if(!stay.state.equals("CONFIRMED") || !now.isBefore(stay.noShowAt)) throw new AuthFailure(409,"INVALID_TRANSITION");
        var noon=stay.arrival.atTime(12,0).atZone(ZoneId.of(stay.zone)).toInstant();
        return calculate(now,noon,stay.firstTotal,stay.firstNet,paid);
    }

    @Transactional
    public Preview preview(UUID guest,UUID id) {
        var stay=lock(guest,id);
        var balance=PaidBalance.lock(db,id);
        var now=clock.instant();
        var amounts=assess(stay,now,balance.available());
        var token=UUID.randomUUID();
        var expiry=now.plusSeconds(300);
        db.sql("delete from cancellation_preview where booking_id=? and accepted_at is null and expires_at<=?")
            .params(id,Timestamp.from(now)).update();
        db.sql("""
            insert into cancellation_preview(id,booking_id,version,expires_at,retained,due,settlement) values (?,?,?,?,?,?,cast(? as jsonb))
            """).params(token,id,stay.version,Timestamp.from(expiry),amounts.retained,stay.due,snapshot(balance,amounts)).update();
        return new Preview(token,expiry,amounts.retained.toPlainString(),amounts.refund.toPlainString(),amounts.due.toPlainString(),
            balance.collected().toPlainString(),balance.committed().toPlainString(),balance.allocate(amounts.refund));
    }
}
