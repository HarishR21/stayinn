package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class BookingLocks {
    private final JdbcClient db;
    private final Clock clock;
    record Hotel(UUID ownerId,String name,String zone,BigDecimal commission) {}

    String guest(UUID id) {
        return db.sql("select email from account where id=? and role='GUEST' and status='ACTIVE' for update")
            .param(id).query(String.class).optional().orElseThrow(()->new AuthFailure(403,"ACCESS_DENIED"));
    }

    Hotel hotel(UUID id) {
        var failure=new AuthFailure(409,"HOTEL_UNAVAILABLE");
        var owner=db.sql("select owner_id from hotel where id=?").param(id).query(UUID.class).optional().orElseThrow(()->failure);
        db.sql("select id from account where id=? and status='ACTIVE' for update")
            .param(owner).query(UUID.class).optional().orElseThrow(()->failure);
        var hotel=db.sql("select owner_id,name,zone,commission from hotel where id=? and owner_id=? for update")
            .params(id,owner).query(Hotel.class).optional().orElseThrow(()->failure);
        if (!db.sql("select exists(select from sellable_hotel where id=?)").param(id).query(Boolean.class).single())
            throw failure;
        return hotel;
    }

    void checkOverlap(UUID guest,BookingInput input) {
        if (db.sql("""
            select exists(select from booking b join booked_stay s on s.booking_id=b.id
                where b.guest_id=? and s.hotel_id=? and s.arrival<? and s.departure>?
                and (state in ('CONFIRMED','CHECKED_IN') or (state='PENDING_PAYMENT' and expires_at>?)))
            """).params(guest,input.hotelId(),input.stay().checkOut(),input.stay().checkIn(),Timestamp.from(clock.instant()))
            .query(Boolean.class).single()) throw new AuthFailure(409,"GUEST_OVERLAP");
    }
}
