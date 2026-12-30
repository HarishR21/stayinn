package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.NightlyStock;
import com.stayinn.search.StayOptions.*;
import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class BookingInventory {
    private final JdbcClient db;
    private final NightlyStock stock;
    private final ObjectMapper json;

    Set<UUID> lock(BookingInput input,String zone) {
        var types=new TreeSet<UUID>();
        input.stay().rooms().forEach(r->types.add(r.roomTypeId()));
        stock.lock(input.hotelId(),types);
        stock.refresh(input.hotelId(),zone,types);
        return types;
    }

    void sell(UUID id,String reference,BookingInput input,StayQuote quote,Set<UUID> types,String zone,Instant deadline) {
        sellRange(id,reference,input,quote,types,zone,deadline,quote.checkIn(),quote.checkOut(),null);
    }

    void reserve(MoveSource s,StayQuote q,UUID move,Instant deadline) {
        var range=additional(s.quote(),q);
        sellRange(s.id(),s.reference(),s.input(),q,lock(s.input(),s.zone()),s.zone(),deadline,range.start,range.end,move);
    }

    record Range(LocalDate start,LocalDate end) {}

    static Range additional(StayQuote old,StayQuote next) {
        var start=next.checkIn();
        var end=next.checkOut();
        if(start.isBefore(old.checkIn()) && end.isAfter(old.checkIn())) end=old.checkIn();
        if(start.isBefore(old.checkOut()) && start.isAfter(old.checkIn())) start=old.checkOut();
        return new Range(start,end);
    }

    void releaseMove(MoveSource source,UUID move,Instant now) {
        lock(source.input(),source.zone());
        db.sql("""
            with released as (
                update room_commitment set released_at=? where move_id=? and released_at is null
                returning type_id,arrival,departure
            ), counts as (
                select type_id,arrival,departure,count(*) rooms from released group by type_id,arrival,departure
            )
            update nightly_inventory n set held=held-c.rooms from counts c
            where n.type_id=c.type_id and stay_date>=c.arrival and stay_date<c.departure
            """).params(Timestamp.from(now),move).update();
    }

    private void sellRange(UUID id,String reference,BookingInput input,StayQuote quote,Set<UUID> types,
                           String zone,Instant deadline,LocalDate start,LocalDate end,UUID move) {
        for(int i=0;i<quote.rooms().size();i++) {
            var room=input.stay().rooms().get(i);
            var type=room.roomTypeId();
            int changed=db.sql("""
                update nightly_inventory set held=held+?,sold=sold+? where type_id=? and stay_date>=? and stay_date<?
                    and blocked+held+sold<total
                """).params(deadline==null?0:1,deadline==null?1:0,type,start,end).update();
            if(changed!=end.toEpochDay()-start.toEpochDay()) throw new AuthFailure(409,"SOLD_OUT");
            var snapshot=json.writeValueAsString(Map.of("position",i+1,"room",quote.rooms().get(i)));
            db.sql("""
                insert into room_commitment(id,booking_id,booking_reference,type_id,room_id,arrival,departure,
                    adults,children,hold_until,move_id,snapshot)
                select ?,?,?,t.id,(select id from physical_room where type_id=t.id and active order by id limit 1),
                       ?,?,?,?,?,?,cast(? as jsonb) || jsonb_build_object(
                           'maxOccupancy',t.max_occupancy,'maxAdults',t.max_adults,'maxChildren',t.max_children)
                from room_type t where t.id=?
                """).params(UUID.randomUUID(),id,reference,start,end,
                    room.adults().intValueExact(),room.children().intValueExact(),deadline==null?null:Timestamp.from(deadline),move,snapshot,type).update();
        }
        // RoomSchedule reassigns provisional placements as a group, respecting fixed rooms and blocks.
        stock.refresh(input.hotelId(),zone,types);
    }

    void release(UUID booking,UUID hotel,Instant now,boolean retainFirst) {
        var types=db.sql("select distinct type_id from room_commitment where booking_id=?")
            .param(booking).query(UUID.class).list();
        if(types.isEmpty()) throw new IllegalStateException("Missing booked rooms");
        stock.lock(hotel,types);
        db.sql("""
            with released as (
                update room_commitment set released_at=? where booking_id=? and released_at is null
                returning type_id,arrival,departure
            ), counts as (
                select type_id,arrival,departure,count(*) rooms from released group by type_id,arrival,departure
            )
            update nightly_inventory n set sold=sold-c.rooms from counts c
            where n.type_id=c.type_id and stay_date>=c.arrival+? and stay_date<c.departure
            """).params(Timestamp.from(now),booking,retainFirst?1:0).update();
    }
}
