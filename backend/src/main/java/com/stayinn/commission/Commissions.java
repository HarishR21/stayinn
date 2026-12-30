package com.stayinn.commission;

import com.stayinn.auth.AuthFailure;
import com.stayinn.notification.Outbox;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class Commissions {
    private final JdbcClient db;
    private final Clock clock;
    private final Outbox outbox;

    public record CommissionChange(int version,UUID actorId,String actorName,Instant occurredAt,
                                   String previousRate,String newRate) {}
    public record HotelCommission(String rate,int version,List<CommissionChange> history) {}
    private record Current(String name,BigDecimal commission,int commissionVersion) {}

    private static AuthFailure missing() { return new AuthFailure(404,"RESOURCE_NOT_FOUND"); }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public HotelCommission read(UUID id) {
        var current=db.sql("select name,commission,commission_version from hotel where id=?")
            .param(id).query(Current.class).optional().orElseThrow(Commissions::missing);
        return summary(id,current);
    }

    private HotelCommission summary(UUID id,Current current) {
        var history=db.sql("""
            select h.version,h.actor_id,a.full_name actor_name,h.occurred_at,h.previous_rate::text,h.new_rate::text
            from commission_history h join account a on a.id=h.actor_id
            where h.hotel_id=? order by h.version desc
            """).param(id).query(CommissionChange.class).list();
        return new HotelCommission(current.commission().toPlainString(),current.commissionVersion(),history);
    }

    @Transactional
    public HotelCommission change(UUID actor,UUID id,int version,String rate) {
        if (rate==null || !rate.matches("[0-9]{1,3}(?:[.][0-9]{1,2})?"))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        var next=new BigDecimal(rate).setScale(2);
        if (next.compareTo(BigDecimal.valueOf(100))>0) throw new AuthFailure(400,"VALIDATION_FAILED");

        // Match BookingLocks.hotel and hotel decisions: owner first, then the rate snapshot source.
        var owner=db.sql("select a.id from account a join hotel h on h.owner_id=a.id where h.id=? for key share of a")
            .param(id).query(UUID.class).optional().orElseThrow(Commissions::missing);
        var previous=db.sql("select name,commission,commission_version from hotel where id=? and owner_id=? for update")
            .params(id,owner).query(Current.class).optional().orElseThrow(Commissions::missing);
        if (version!=previous.commissionVersion()) throw new AuthFailure(409,"STALE_VERSION");
        if (previous.commission().compareTo(next)==0) return summary(id,previous);

        db.sql("update hotel set commission=?,commission_version=commission_version+1 where id=?")
            .params(next,id).update();
        db.sql("""
            insert into commission_history(hotel_id,version,actor_id,occurred_at,previous_rate,new_rate)
            values (?,?,?,?,?,?)
            """).params(id,version+1,actor,Timestamp.from(clock.instant()),previous.commission(),next).update();
        outbox.enqueue("COMMISSION_CHANGED",id,"StayInn hotel commission changed",
            "Commission for "+previous.name()+" changed from "+previous.commission().toPlainString()+"% to "+
            next.toPlainString()+"% for new bookings. Existing bookings keep their original rate.",List.of(owner));
        return summary(id,new Current(previous.name(),next,version+1));
    }
}
