package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.NightlyStock;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class Departures {
    private final DepartureSettlement settlement;
    private final BookingHistory history;
    private final NightlyStock stock;
    private final JdbcClient db;
    private final Clock clock;

    public record CheckOut(@NotNull UUID previewId,@NotNull Boolean refundUnused,@Valid Arrivals.DeskPayment manualRefund) {}
    public record DepartureResult(String state,Instant occurredAt,int releasedNights,String refund,String retained) {}

    public DepartureSettlement.DeparturePreview preview(UUID actor,UUID hotel,UUID booking) {
        return settlement.preview(actor,hotel,booking);
    }

    public DepartureResult complete(UUID actor,UUID hotel,UUID id,CheckOut request) {
        var context=settlement.lock(actor,hotel,id);
        var types=db.sql("""
            select distinct type_id from room_commitment where booking_id=? and fixed and released_at is null
            """).param(id).query(UUID.class).list();
        if(types.isEmpty()) throw new AuthFailure(409,"INVALID_TRANSITION");
        stock.lock(hotel,types);
        var now=clock.instant();
        var amounts=settlement.validate(context,actor,id,request.previewId,now);
        if(request.refundUnused && amounts.total().signum()==0) throw new AuthFailure(400,"VALIDATION_FAILED");
        var refund=request.refundUnused?amounts.total():new BigDecimal("0.00");
        var source=context.source();
        var retained=new BigDecimal(source.quote().totalPrice()).subtract(refund);
        var net=request.refundUnused?source.retainedNet().subtract(amounts.net()):source.retainedNet();
        var commission=Settlement.commission(net,source.commissionRate());
        var time=Timestamp.from(now);
        var until=amounts.usedUntil();
        var local=context.local(now);
        // A departure after 11 consumes the local date but ends physical occupancy immediately.
        var midnight=until.atStartOfDay(local.getZone()).toInstant();
        boolean keepTonight=midnight.isAfter(now);
        int changed=db.sql("""
            update room_commitment set departure=?,released_at=?,retained_until=?
            where booking_id=? and fixed and released_at is null
            """).params(until,keepTonight?null:time,keepTonight?Timestamp.from(midnight):null,id).update();
        if(changed!=source.quote().rooms().size()) throw new AuthFailure(409,"ROOM_COMMITTED");
        db.sql("""
            update nightly_inventory n set sold=sold-c.rooms from (
                select type_id,count(*) rooms from room_commitment where booking_id=? and fixed group by type_id
            ) c where n.type_id=c.type_id and stay_date>=? and stay_date<?
            """).params(id,until,source.quote().checkOut()).update();
        db.sql("""
            update booked_stay set state='CHECKED_OUT',version=version+1,checked_out_at=?,used_until=?,
                checkout_refund=?,retained_charge=?,retained_net=?,commission=?,payout=? where booking_id=?
            """).params(time,until,refund,retained,net,commission,net.subtract(commission),id).update();
        settlement.refund(context,actor,id,refund,request.manualRefund,now);
        db.sql("""
            insert into booking_history(booking_id,version,occurred_at,actor_type,actor_id,previous_state,next_state,trigger_name)
            values (?,?,?,'PARTNER',?,'CHECKED_IN','CHECKED_OUT',?)
            """).params(id,context.stay().version()+1,time,actor,request.refundUnused?"CHECK_OUT_REFUND":"CHECK_OUT").update();
        db.sql("delete from checkout_preview where booking_id=?").param(id).update();
        history.deskNotification(id,false);
        return new DepartureResult("CHECKED_OUT",now,amounts.nights().size(),refund.toPlainString(),retained.toPlainString());
    }
}
