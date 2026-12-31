package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.search.StayOptions.StayQuote;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class DepartureSettlement {
    private final BookingHistory history;
    private final JdbcClient db;
    private final Arrivals arrivals;
    private final Refunds refunds;
    private final ObjectMapper json;
    private final Clock clock;

    record Source(StayQuote quote,BigDecimal retainedNet,BigDecimal commissionRate,Instant checkedIn) {}
    record Context(Arrivals.Stay stay,Source source,PaidBalance online,BigDecimal desk) {
        ZonedDateTime local(Instant at) {
            return at.atZone(ZoneId.of(stay.zone()));
        }
        DepartureAmounts amounts(Instant at) {
            if(at.isBefore(source.checkedIn)) throw new AuthFailure(409,"INVALID_TRANSITION");
            return DepartureAmounts.calculate(source.quote,local(at));
        }
    }
    record Plan(DepartureAmounts amounts,PaidBalance online,BigDecimal desk) {}
    public record DeparturePreview(UUID previewId,Instant expiresAt,Instant checkedInAt,LocalDate scheduledDeparture,
        String zone,List<DepartureAmounts.UnusedNight> unusedNights,String refundable,String method) {}

    Context lock(UUID actor,UUID hotel,UUID id) {
        var stay=arrivals.lock(actor,hotel,id);
        if(!"CHECKED_IN".equals(stay.state())) throw new AuthFailure(409,"INVALID_TRANSITION");
        var source=db.sql("select quote,retained_net,commission_rate,checked_in_at from booked_stay where booking_id=?")
            .param(id).query((r,i)->new Source(json.readValue(r.getString(1),StayQuote.class),
                r.getBigDecimal(2),r.getBigDecimal(3),r.getTimestamp(4).toInstant())).single();
        var online=PaidBalance.lock(db,id);
        var desk=db.sql("select amount from desk_receipt where booking_id=? for update")
            .param(id).query(BigDecimal.class).optional().orElse(BigDecimal.ZERO);
        if(online.available().add(desk).compareTo(new BigDecimal(source.quote.totalPrice()))!=0)
            throw new AuthFailure(409,"DESK_BALANCE_CHANGED");
        return new Context(stay,source,online,desk);
    }

    private String snapshot(Context context,DepartureAmounts amounts) {
        return json.writeValueAsString(new Plan(amounts,context.online,context.desk));
    }

    DeparturePreview preview(UUID actor,UUID hotel,UUID id) {
        var context=lock(actor,hotel,id);
        var now=clock.instant();
        var amounts=context.amounts(now);
        var token=UUID.randomUUID();
        var expiry=now.plusSeconds(300);
        db.sql("delete from checkout_preview where booking_id=? and expires_at<=?")
            .params(id,Timestamp.from(now)).update();
        db.sql("""
            insert into checkout_preview(id,booking_id,actor_id,version,used_until,expires_at,settlement)
            values(?,?,?,?,?,?,cast(? as jsonb))
            """).params(token,id,actor,context.stay.version(),amounts.usedUntil(),Timestamp.from(expiry),
                snapshot(context,amounts)).update();
        return new DeparturePreview(token,expiry,context.source.checkedIn,context.source.quote.checkOut(),
            context.stay.zone(),amounts.nights(),amounts.total().toPlainString(),context.stay.method());
    }

    DepartureAmounts validate(Context context,UUID actor,UUID id,UUID token,Instant now) {
        var amounts=context.amounts(now);
        int found=db.sql("""
            delete from checkout_preview where id=? and booking_id=? and actor_id=? and version=?
              and used_until=? and expires_at>? and settlement=cast(? as jsonb)
            """).params(token,id,actor,context.stay.version(),amounts.usedUntil(),Timestamp.from(now),
                snapshot(context,amounts)).update();
        if(found!=1) throw new AuthFailure(409,"PREVIEW_STALE");
        return amounts;
    }

    void refund(Context context,UUID actor,UUID id,BigDecimal amount,Arrivals.DeskPayment manual,Instant now) {
        if(amount.signum()>0 && context.desk.signum()>0) {
            if(manual==null || new BigDecimal(manual.amount()).compareTo(amount)!=0)
                throw new AuthFailure(409,"DESK_BALANCE_CHANGED");
            db.sql("""
                insert into desk_refund(booking_id,method,amount,reference,actor_id,paid_at) values(?,?,?,?,?,?)
                """).params(id,manual.method().name(),amount,manual.reference(),actor,Timestamp.from(now)).update();
            history.guestMessage(id,"REFUND_COMPLETED","Refund completed","The hotel returned INR "+amount.toPlainString()+".");
        } else {
            if(manual!=null) throw new AuthFailure(400,"VALIDATION_FAILED");
            for(var portion:context.online.allocate(amount))
                refunds.request(id,portion.paymentId(),new BigDecimal(portion.amount()),"EARLY_CHECKOUT");
        }
    }
}
