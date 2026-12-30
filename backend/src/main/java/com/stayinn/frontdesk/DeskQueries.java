package com.stayinn.frontdesk;

import com.stayinn.auth.AuthFailure;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class DeskQueries {
    private final JdbcClient db;
    private final Clock clock;
    public enum Queue {
        ARRIVALS("state='CONFIRMED' and arrival=:today"),
        DEPARTURES("state='CHECKED_IN' and departure=:today"),
        CURRENT("state='CHECKED_IN'"),
        OVERDUE("state='CHECKED_IN' and (departure<:today or (departure=:today and :late))"),
        BALANCES("due>0 and method='PAY_AT_HOTEL' and (state in ('CANCELLED','NO_SHOW') or (state='CONFIRMED' and no_show_at>:now))"),
        NO_SHOWS("state='NO_SHOW'");
        final String filter;
        Queue(String filter) { this.filter=filter; }
    }
    public record DeskHotel(UUID id,String name,String zone) {}
    public record DeskStay(UUID bookingId,String reference,String guest,String requests,LocalDate arrival,
        LocalDate departure,String state,int version,String method,String total,String due,String numbers,
        boolean eligible,boolean overdue,String retainedCharge,String noShowRefund,String noShowRefunded,
        boolean refundFailed,boolean awaitingSweep) {}
    public record DeskPage(DeskHotel hotel,Instant now,Map<String,Long> counts,List<DeskStay> items) {}

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public DeskPage list(UUID actor,UUID hotel,Queue queue,String search,int page) {
        if(page<0 || search.length()>100) throw new AuthFailure(400,"VALIDATION_FAILED");
        var property=db.sql("""
            select id,name,zone from hotel where id=? and owner_id=? and status in ('APPROVED','SUSPENDED')
            """).params(hotel,actor).query(DeskHotel.class).optional()
            .orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        var now=clock.instant().atZone(ZoneId.of(property.zone));
        var params=Map.of("hotel",hotel,"now",java.sql.Timestamp.from(now.toInstant()),
            "today",now.toLocalDate(),"late",now.toLocalTime().isAfter(LocalTime.of(11,0)),
            "search",search.strip(),"offset",10L*page,"open",!now.toLocalTime().isBefore(LocalTime.NOON)
                && now.toLocalTime().isBefore(LocalTime.of(23,59)));
        String from=" from booked_stay s join booking b on b.id=s.booking_id ";
        String filter="""
            where s.hotel_id=:hotel and (strpos(lower(b.reference),lower(:search))>0
                or strpos(lower(b.request_body::jsonb->>'primaryName'),lower(:search))>0)
            """;
        var counts=new LinkedHashMap<String,Long>();
        for(var q:Queue.values())
            counts.put(q.name(),db.sql("select count(*) "+from+filter+" and "+q.filter)
                .params(params).query(Long.class).single());
        var rows=db.sql("""
            select booking_id,reference,b.request_body::jsonb->>'primaryName' as guest,
                b.request_body::jsonb->>'requests' as requests,arrival,departure,state,version,method,
                total::text as total,due::text as due,
                (select string_agg(assigned_number,', ' order by snapshot->>'position')
                 from room_commitment where booking_id=b.id and fixed) as numbers,
                retained_charge::text as retained_charge,
                (state='CONFIRMED' and no_show_at<=:now) as awaiting_sweep,
                (state='CONFIRMED' and arrival=:today and :open and no_show_at>:now) as eligible,
                settlement.*,
            """+"("+Queue.OVERDUE.filter+") as overdue "+from+"""
                cross join lateral (
                    select coalesce(sum(r.amount),0.00)::text as no_show_refund,
                        coalesce(sum(r.amount) filter(where r.status='PROCESSED'),0.00)::text as no_show_refunded,
                        coalesce(bool_or(r.status='FAILED'),false) as refund_failed
                    from payment_refund r join payment_receipt p using(payment_id)
                    where s.state='NO_SHOW' and p.booking_id=b.id and r.reason='NO_SHOW'
                ) settlement
            """+filter+" and "+queue.filter+
            (queue==Queue.NO_SHOWS?" order by arrival desc,reference":" order by arrival,reference")+
            " limit 10 offset :offset").params(params).query(DeskStay.class).list();
        return new DeskPage(property,now.toInstant(),counts,rows);
    }
}
