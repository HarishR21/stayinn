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
    private final BookingInventory inventory;
    private final ApplicationEventPublisher events;

    record Stay(UUID bookingId,UUID guestId,UUID hotelId,UUID ownerId,String reference,String state,int version,
                LocalDate arrival,String zone,Instant noShowAt,BigDecimal firstTotal,BigDecimal firstNet,
                BigDecimal commissionRate,BigDecimal due) {}
    public record Preview(UUID previewId,Instant expiresAt,String retained,String refund,String amountDue) {}
    record Amounts(BigDecimal retained,BigDecimal net,BigDecimal due,BigDecimal refund) {}

    static Amounts calculate(Instant now,Instant noon,BigDecimal first,BigDecimal firstNet,BigDecimal paid) {
        var zero=BigDecimal.ZERO.setScale(2);
        boolean late=!now.isBefore(noon.minus(Duration.ofHours(24)));
        var charge=late?first:zero;
        return new Amounts(charge,late?firstNet:zero,charge.subtract(paid).max(zero),paid.subtract(charge).max(zero));
    }

    private Stay lock(UUID guest,UUID id) {
        return db.sql("""
            select s.booking_id,b.guest_id,s.hotel_id,h.owner_id,b.reference,s.state,s.version,s.arrival,
                s.zone,s.no_show_at,s.first_total,s.first_net,s.commission_rate,s.due
            from booked_stay s join booking b on s.booking_id=b.id join hotel h on h.id=s.hotel_id
            where s.booking_id=? and b.guest_id=? for update of s
            """).params(id,guest).query(Stay.class).optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
    }

    private Amounts assess(Stay stay,Instant now) {
        if(!stay.state.equals("CONFIRMED") || !now.isBefore(stay.noShowAt)) throw new AuthFailure(409,"INVALID_TRANSITION");
        var noon=stay.arrival.atTime(12,0).atZone(ZoneId.of(stay.zone)).toInstant();
        return calculate(now,noon,stay.firstTotal,stay.firstNet,BigDecimal.ZERO.setScale(2));
    }

    @Transactional
    public Preview preview(UUID guest,UUID id) {
        var stay=lock(guest,id);
        var now=clock.instant();
        var amounts=assess(stay,now);
        var token=UUID.randomUUID();
        var expiry=now.plusSeconds(300);
        db.sql("delete from cancellation_preview where booking_id=? and accepted_at is null and expires_at<=?")
            .params(id,Timestamp.from(now)).update();
        db.sql("""
            insert into cancellation_preview(id,booking_id,version,expires_at,retained,due) values (?,?,?,?,?,?)
            """).params(token,id,stay.version,Timestamp.from(expiry),amounts.retained,stay.due).update();
        return new Preview(token,expiry,amounts.retained.toPlainString(),amounts.refund.toPlainString(),amounts.due.toPlainString());
    }
}
