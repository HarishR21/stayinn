package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.coupon.CouponService;
import com.stayinn.search.StayOptions;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class BookingService {
    private final RazorpaySettings settings;
    private final BookingLocks locks;
    private final BookingInventory inventory;
    private final BookingHistory history;
    private final CouponService coupons;
    private final StayOptions options;
    private final JdbcClient db;
    private final ObjectMapper json;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final String LETTERS="23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    record Changed(UUID id,UUID guest,UUID owner,String reference,int version,String previous,
                   String state,String trigger,Instant now) {}
    record Prior(UUID id,String requestBody) {}

    private String identify(UUID id,UUID guest,UUID key,String body) {
        while(true) {
            var code=new StringBuilder("STY-");
            for(int i=0;i<10;i++) code.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
            if(db.sql("""
                insert into booking(id,guest_id,reference,creation_key,request_body)
                values (?,?,?,?,?) on conflict(reference) do nothing
                """).params(id,guest,code.toString(),key,body).update()==1) return code.toString();
        }
    }

    @Transactional
    public UUID create(UUID guest,UUID key,BookingInput input) {
        var email=locks.guest(guest);
        var body=json.writeValueAsString(input);
        var prior=db.sql("select id,request_body from booking where guest_id=? and creation_key=?")
            .params(guest,key).query(Prior.class).optional();
        if(prior.isPresent()) {
            if(!body.equals(prior.get().requestBody)) throw new AuthFailure(409,"IDEMPOTENCY_CONFLICT");
            return prior.get().id;
        }
        input.validate();
        locks.checkOverlap(guest,input);
        var hotel=locks.hotel(input.hotelId());
        var types=inventory.lock(input,hotel.zone());
        var coupon=input.coupon()==null?null:coupons.forBooking(input.coupon());
        var quote=options.accepted(guest,input.hotelId(),input.stay(),input.coupon(),input.quoteId());
        var amounts=Settlement.from(quote,input.method());
        var commission=Settlement.commission(amounts.net(),hotel.commission());
        var zone=ZoneId.of(hotel.zone());
        var now=clock.instant();
        boolean online=input.method()==BookingInput.Method.ONLINE;
        if(online && !settings.enabled()) throw new AuthFailure(409,"PAYMENTS_DISABLED");
        if(online && amounts.total().compareTo(java.math.BigDecimal.ONE)<0) throw new AuthFailure(400,"PAYMENT_MINIMUM");
        var deadline=online?now.plusSeconds(600):null;
        var state=online?"PENDING_PAYMENT":"CONFIRMED";
        var arrival=quote.checkIn();
        if(!now.isBefore(arrival.atTime(22,0).atZone(zone).toInstant())) throw new AuthFailure(400,"STAY_DATES");
        var id=UUID.randomUUID();
        var reference=identify(id,guest,key,body);
        if(coupon!=null) coupons.allocate(id,guest,coupon,deadline,amounts.subtotal(),Math.toIntExact(quote.checkOut().toEpochDay()-arrival.toEpochDay()));
        db.sql("""
            insert into booked_stay(booking_id,hotel_id,arrival,departure,zone,hotel_name,created_at,no_show_at,
                expires_at,state,method,quote,coupon_terms,email,total,first_total,first_net,retained_net,commission_rate,commission,payout,due)
            values (?,?,?,?,?,?,?,?,?,?,?,cast(? as jsonb),cast(? as jsonb),?,?,?,?,?,?,?,?,?)
            """).params(id,input.hotelId(),arrival,quote.checkOut(),hotel.zone(),hotel.name(),Timestamp.from(now),
                Timestamp.from(arrival.atTime(23,59).atZone(zone).toInstant()),deadline==null?null:Timestamp.from(deadline),state,input.method().name(),
                json.writeValueAsString(quote),coupon==null?null:json.writeValueAsString(coupon.terms()),email,
                amounts.total(),amounts.firstTotal(),amounts.firstNet(),amounts.net(),hotel.commission(),commission,
                amounts.net().subtract(commission),amounts.total()).update();
        inventory.sell(id,reference,input,quote,types,hotel.zone(),deadline);
        amounts.recordZero(db,id,now);
        if(amounts.total().signum()==0)
            history.guestMessage(id,"PAYMENT_SUCCESS","No payment due","Your total for "+reference+" is INR 0.00.");
        events.publishEvent(new Changed(id,guest,hotel.ownerId(),reference,1,null,state,input.method().name(),now));
        return id;
    }
}
