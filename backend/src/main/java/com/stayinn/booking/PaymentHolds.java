package com.stayinn.booking;

import com.stayinn.jobs.Work;
import com.stayinn.auth.AuthFailure;
import com.stayinn.coupon.CouponService;
import com.stayinn.inventory.NightlyStock;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentHolds {
    private final JdbcClient db;
    private final NightlyStock stock;
    private final CouponService coupons;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;

    record Hold(UUID bookingId,UUID guestId,UUID hotelId,UUID ownerId,String reference,int version,
                String state,Instant expiresAt,BigDecimal total) {
        boolean pending() { return state.equals("PENDING_PAYMENT"); }
    }

    Hold lock(UUID guest,UUID id) {
        var h=db.sql("""
            select s.booking_id,b.guest_id,s.hotel_id,h.owner_id,b.reference,s.version,s.state,s.expires_at,s.total
            from booked_stay s join booking b on b.id=s.booking_id join hotel h on h.id=s.hotel_id
            where b.id=? and b.guest_id=? for update of s
            """).params(id,guest).query(Hold.class).optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        if(h.pending()) {
            stock.lock(h.hotelId,db.sql("select distinct type_id from room_commitment where booking_id=?")
                .param(id).query(UUID.class).list());
            coupons.lockReservation(id);
        }
        return h;
    }

    boolean live(Hold h) {
        if(!h.pending()) return false;
        if(clock.instant().isBefore(h.expiresAt)) return true;
        finish(h,"EXPIRED");
        return false;
    }

    boolean finish(Hold h,String requested) {
        var now=clock.instant();
        var state=now.isBefore(h.expiresAt)?requested:"EXPIRED";
        boolean paid=state.equals("CONFIRMED");
        var stamp=Timestamp.from(now);
        // Only commitments still held can decrement inventory. RoomSchedule may have released some.
        db.sql("""
            with changed as (
                update room_commitment set hold_until=null,released_at=?
                where booking_id=? and released_at is null and hold_until is not null
                returning type_id,arrival,departure
            ), counts as (
                select type_id,arrival,departure,count(*) rooms from changed group by type_id,arrival,departure
            )
            update nightly_inventory n set held=held-c.rooms,sold=sold+case when ? then c.rooms else 0 end
            from counts c where n.type_id=c.type_id and stay_date>=c.arrival and stay_date<c.departure
            """).params(paid?null:stamp,h.bookingId,paid).update();
        coupons.settleReservation(h.bookingId,paid);
        db.sql("""
            update booked_stay set state=?,version=version+1,due=0,retained_charge=case when ? then null else 0 end,
                retained_net=case when ? then retained_net else 0 end,
                commission=case when ? then commission else 0 end,payout=case when ? then payout else 0 end
            where booking_id=? and state='PENDING_PAYMENT'
            """).params(state,paid,paid,paid,paid,h.bookingId).update();
        events.publishEvent(new BookingService.Changed(h.bookingId,h.guestId,h.ownerId,h.reference,h.version+1,
            h.state,state,paid?"PAYMENT_CAPTURED":state.equals("EXPIRED")?"HOLD_TIMEOUT":"GUEST_CANCEL",now));
        return paid;
    }

    record Due(UUID guestId,UUID bookingId) {}
    public void expireDue(UUID guest) { expireDue(guest,new Work()); }

    public void expireDue(UUID guest,Work work) {
        var due=db.sql("""
            select guest_id,booking_id from booking join booked_stay on booking.id=booking_id
            where state='PENDING_PAYMENT' and expires_at<=? and (cast(? as uuid) is null or guest_id=?)
            """).params(Timestamp.from(clock.instant()),guest,guest).query(Due.class).list();
        for(var d:due) {
            try {
                boolean eligible=Boolean.TRUE.equals(tx.execute(s->{
                    var hold=lock(d.guestId,d.bookingId);
                    if(!hold.pending() || clock.instant().isBefore(hold.expiresAt)) return false;
                    finish(hold,"EXPIRED");
                    return true;
                }));
                if(eligible) work.processed(); else work.skipped();
            }
            catch(RuntimeException ex) {
                if(guest!=null) throw ex;
                work.failed();
                log.warn("Expiry failed for {}",d.bookingId);
            }
        }
    }
}
