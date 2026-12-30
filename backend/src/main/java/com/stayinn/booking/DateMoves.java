package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.search.StayOptions;
import com.stayinn.search.StayOptions.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class DateMoves {
    private final MovePreviews previews;
    private final MoveCommit commit;
    private final BookingInventory inventory;
    private final JdbcClient db;
    private final ObjectMapper json;
    private final Clock clock;

    record Held(UUID id,Instant expiresAt,String plan,int version) {}
    record Charge(UUID id,Instant expiresAt,BigDecimal amount) {}

    @Transactional
    public void confirm(UUID guest,UUID booking,UUID id) {
        previews.accept(guest,booking,id).ifPresent(accepted->{
            var s=accepted.source();
            var plan=accepted.plan();
            var now=clock.instant();
            if(!now.isBefore(s.cutoff())) throw new AuthFailure(409,"CHANGE_UNAVAILABLE");
            if(!plan.payable()) {
                commit.apply(s,id,plan,now);
                return;
            }
            var deadline=now.plusSeconds(600);
            if(deadline.isAfter(s.cutoff())) deadline=s.cutoff();
            inventory.reserve(s,plan.replacement(),id,deadline);
            db.sql("update stay_move set status='HELD',expires_at=? where id=?")
                .params(Timestamp.from(deadline),id).update();
        });
    }

    private Optional<Held> held(UUID booking) {
        return db.sql("""
            select id,expires_at,plan::text plan,version from stay_move
            where booking_id=? and status='HELD' for update
            """).param(booking).query(Held.class).optional();
    }

    Charge charge(UUID guest,UUID booking) {
        var source=MoveSource.lock(db,json,guest,booking);
        return held(booking).map(h->{
            if(!clock.instant().isBefore(h.expiresAt)) {
                close(source,h,"EXPIRED");
                return null;
            }
            return new Charge(h.id,h.expiresAt,new BigDecimal(json.readValue(h.plan,MovePricing.Plan.class).topUp()));
        }).orElse(null);
    }

    @Transactional
    public void abandon(UUID guest,UUID booking,UUID move) {
        end(guest,booking,move,"ABANDONED");
    }

    void end(UUID guest,UUID booking,UUID move,String reason) {
        var source=MoveSource.lock(db,json,guest,booking);
        held(booking).filter(h->move==null || move.equals(h.id)).ifPresent(h->close(source,h,reason));
    }

    private void close(MoveSource s,Held h,String reason) {
        var now=clock.instant();
        inventory.releaseMove(s,h.id,now);
        db.sql("update stay_move set status=?,finished_at=? where id=?")
            .params(reason,Timestamp.from(now),h.id).update();
    }

    boolean capture(UUID guest,UUID booking,UUID move,BigDecimal amount) {
        var s=MoveSource.lock(db,json,guest,booking);
        var h=held(booking).filter(item->item.id.equals(move)).orElse(null);
        if(h==null) return false;
        var plan=json.readValue(h.plan,MovePricing.Plan.class);
        inventory.lock(s.input(),s.zone());
        var now=clock.instant();
        if(!now.isBefore(h.expiresAt) || !s.state().equals("CONFIRMED") || h.version!=s.version()
            || amount.compareTo(new BigDecimal(plan.topUp()))!=0) {
            close(s,h,"EXPIRED");
            return false;
        }
        inventory.releaseMove(s,h.id,now);
        commit.apply(s,move,plan,now);
        return true;
    }
}
