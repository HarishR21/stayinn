package com.stayinn.booking;

import com.stayinn.coupon.CouponTerms;
import com.stayinn.search.StayOptions.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.ObjectMapper;

record MoveSource(UUID id, UUID guest, UUID owner, String reference, int version, String state,
                  String zone, BookingInput input, StayQuote quote, CouponTerms terms,
                  BigDecimal commissionRate, BigDecimal due) {
    static MoveSource lock(JdbcClient db,ObjectMapper json,UUID guest,UUID booking) {
        return db.sql("""
            select b.reference,b.request_body,h.owner_id,s.* from booking b
            join booked_stay s on b.id=s.booking_id join hotel h on h.id=s.hotel_id
            where b.id=? and b.guest_id=? for update of s
            """).params(booking,guest).query((r,i)->new MoveSource(booking,guest,r.getObject("owner_id",UUID.class),
                r.getString("reference"),r.getInt("version"),r.getString("state"),r.getString("zone"),
                json.readValue(r.getString("request_body"),BookingInput.class),
                json.readValue(r.getString("quote"),StayQuote.class),
                r.getString("coupon_terms")==null?null:json.readValue(r.getString("coupon_terms"),CouponTerms.class),
                r.getBigDecimal("commission_rate"),r.getBigDecimal("due")))
            .optional().orElseThrow(()->new com.stayinn.auth.AuthFailure(404,"RESOURCE_NOT_FOUND"));
    }

    void eligible(JdbcClient db,Instant now,LocalDate arrival) {
        if(!state.equals("CONFIRMED") || !now.isBefore(cutoff()) || db.sql("""
            select exists(select from stay_move where booking_id=? and status in ('APPLIED','HELD'))
            """).param(id).query(Boolean.class).single())
            throw new com.stayinn.auth.AuthFailure(409,"CHANGE_UNAVAILABLE");
        var today=LocalDate.ofInstant(now,ZoneId.of(zone));
        if(arrival.equals(quote.checkIn()) || arrival.isBefore(today) || !arrival.isBefore(today.plusDays(180)))
            throw new com.stayinn.auth.AuthFailure(400,"STAY_DATES");
    }

    Instant cutoff() { return quote.checkIn().atTime(12,0).atZone(ZoneId.of(zone)).toInstant(); }

    QuoteRequest dates(LocalDate arrival) {
        long nights=quote.checkOut().toEpochDay()-quote.checkIn().toEpochDay();
        return new QuoteRequest(arrival,arrival.plusDays(nights),input.stay().rooms(),List.of());
    }
}
