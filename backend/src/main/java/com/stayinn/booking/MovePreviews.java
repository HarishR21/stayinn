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
public class MovePreviews {
    private final BookingLocks locks;
    private final MovePricing pricing;
    private final JdbcClient db;
    private final ObjectMapper json;
    private final Clock clock;

    public record MovePreview(UUID previewId,Instant expiresAt,MovePricing.Plan plan) {}
    record Accepted(MoveSource source,MovePricing.Plan plan) {}
    record Token(LocalDate arrival,String status) {}

    @Transactional
    public MovePreview preview(UUID guest,UUID booking,LocalDate arrival) {
        locks.guest(guest);
        var source=MoveSource.lock(db,json,guest,booking);
        var plan=pricing.price(source,arrival);
        var id=UUID.randomUUID();
        var now=clock.instant();
        var expiry=now.plusSeconds(300);
        if(expiry.isAfter(source.cutoff())) expiry=source.cutoff();
        db.sql("""
            insert into stay_move(id,booking_id,version,arrival,departure,original,plan,status,created_at,expires_at)
            values (?,?,?,?,?,cast(? as jsonb),cast(? as jsonb),'PREVIEW',?,?)
            """).params(id,booking,source.version(),arrival,plan.replacement().checkOut(),
                json.writeValueAsString(source.quote()),json.writeValueAsString(plan),
                Timestamp.from(now),Timestamp.from(expiry)).update();
        return new MovePreview(id,expiry,plan);
    }

    Optional<Accepted> accept(UUID guest,UUID booking,UUID id) {
        locks.guest(guest);
        var source=MoveSource.lock(db,json,guest,booking);
        var stale=new AuthFailure(409,"PREVIEW_STALE");
        var token=db.sql("select arrival,status from stay_move where id=? and booking_id=? for update")
            .params(id,booking).query(Token.class).optional().orElseThrow(()->stale);
        if(Set.of("APPLIED","HELD").contains(token.status)) return Optional.empty();
        if(!token.status.equals("PREVIEW")) throw stale;
        var plan=pricing.price(source,token.arrival);
        if(!db.sql("""
            select exists(select from stay_move where id=? and version=? and expires_at>? and plan=cast(? as jsonb))
            """).params(id,source.version(),Timestamp.from(clock.instant()),json.writeValueAsString(plan))
                .query(Boolean.class).single()) throw stale;
        return Optional.of(new Accepted(source,plan));
    }
}
