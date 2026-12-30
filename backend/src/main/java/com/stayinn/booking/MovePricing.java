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
public class MovePricing {
    private final BookingLocks locks;
    private final BookingInventory inventory;
    private final StayOptions options;
    private final RazorpaySettings settings;
    private final JdbcClient db;
    private final Clock clock;

    public record Plan(StayQuote original,StayQuote replacement,String coupon,String oldDiscount,
                       String newDiscount,String topUp,String refund,String deskBalance) {
        boolean payable() { return new BigDecimal(topUp).signum()>0; }
    }

    private String discount(StayQuote q) {
        return q.rooms().stream().flatMap(r->r.nights().stream()).map(n->new BigDecimal(n.discount()))
            .reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,java.math.RoundingMode.HALF_UP).toPlainString();
    }

    Plan price(MoveSource source,LocalDate arrival) {
        var now=clock.instant();
        source.eligible(db,now,arrival);
        var stay=source.dates(arrival);
        var input=source.input();
        var hotel=input.hotelId();
        locks.checkOverlap(source.guest(),hotel,stay,source.id());
        var city=db.sql("select city_id from hotel where id=? for update").param(hotel).query(UUID.class).single();
        inventory.lock(input,source.zone());
        var revised=options.replacement(source.id(),hotel,city,stay,input.coupon(),source.terms(),now);
        var zero=new BigDecimal("0.00");
        var total=new BigDecimal(revised.totalPrice());
        boolean desk=input.method()==BookingInput.Method.PAY_AT_HOTEL;
        var delta=desk?zero:total.subtract(new BigDecimal(source.quote().totalPrice()));
        if(delta.signum()>0) {
            if(!settings.enabled()) throw new AuthFailure(409,"PAYMENTS_DISABLED");
            if(delta.compareTo(BigDecimal.ONE)<0) throw new AuthFailure(400,"PAYMENT_MINIMUM");
        }
        return new Plan(source.quote(),revised,input.coupon(),discount(source.quote()),discount(revised),
            delta.max(zero).toPlainString(),delta.negate().max(zero).toPlainString(),desk?total.toPlainString():null);
    }
}
