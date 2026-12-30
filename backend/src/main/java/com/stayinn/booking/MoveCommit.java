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
class MoveCommit {
    private final Refunds refunds;
    private final BookingInventory inventory;
    private final JdbcClient db;
    private final ObjectMapper json;
    private final org.springframework.context.ApplicationEventPublisher events;

    void apply(MoveSource source,UUID id,MovePricing.Plan plan,Instant now) {
        var q=plan.replacement();
        var input=source.input();
        var types=inventory.lock(input,source.zone());
        inventory.release(source.id(),input.hotelId(),now,false);
        inventory.sell(source.id(),source.reference(),input,q,types,source.zone(),null);
        var totals=Settlement.from(q,new BigDecimal(q.totalPrice()).signum()==0?
            BookingInput.Method.ZERO_DUE:BookingInput.Method.ONLINE);
        var commission=Settlement.commission(totals.net(),source.commissionRate());
        var cutoff=q.checkIn().atTime(23,59).atZone(ZoneId.of(source.zone())).toInstant();
        int changed=db.sql("""
            update booked_stay set arrival=?,departure=?,quote=cast(? as jsonb),no_show_at=?,total=?,
                first_total=?,first_net=?,retained_net=?,commission=?,payout=?,due=?,method=?,version=version+1
            where booking_id=? and version=? and state='CONFIRMED'
            """).params(q.checkIn(),q.checkOut(),json.writeValueAsString(q),Timestamp.from(cutoff),
                totals.total(),totals.firstTotal(),totals.firstNet(),totals.net(),commission,
                totals.net().subtract(commission),plan.deskBalance()==null?BigDecimal.ZERO:totals.total(),
                plan.payable()?"ONLINE":input.method().name(),source.id(),source.version()).update();
        if(changed!=1) throw new AuthFailure(409,"CHANGE_UNAVAILABLE");
        db.sql("update stay_move set status='APPLIED',finished_at=? where id=?")
            .params(Timestamp.from(now),id).update();
        var refund=new BigDecimal(plan.refund());
        if(refund.signum()>0) {
            for(var portion:PaidBalance.lock(db,source.id()).allocate(refund))
                refunds.request(source.id(),portion.paymentId(),new BigDecimal(portion.amount()),"DATES_CHANGED");
        }
        events.publishEvent(new BookingService.Changed(source.id(),source.guest(),source.owner(),source.reference(),
            source.version()+1,"CONFIRMED","CONFIRMED","DATES_CHANGED",now));
    }
}
