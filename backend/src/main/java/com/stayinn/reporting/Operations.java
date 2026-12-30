package com.stayinn.reporting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class Operations {
    private final JdbcClient db;

    public record Performance(long active,long blocked,long available,long occupied,String occupiedRevenue,
                              String occupancy,String adr,String revPar) {}
    public record HotelDay(UUID hotelId,String hotel,String city,LocalDate date,Performance metrics) {}
    public record ArrivalRates(long confirmed,long cancelled,long eligible,long missed,String cancellationRate,String noShowRate) {}
    public record ArrivalDay(LocalDate date,ArrivalRates rates) {}

    private static String ratio(BigDecimal amount,long count) {
        return count==0 ? null : amount.divide(BigDecimal.valueOf(count),2,RoundingMode.HALF_UP).toPlainString();
    }
    private static String percent(long n,long d) { return ratio(BigDecimal.valueOf(n).movePointRight(2),d); }

    static Performance performance(long active,long blocked,long occupied,BigDecimal revenue) {
        long available=active-blocked;
        return new Performance(active,blocked,available,occupied,revenue.setScale(2).toPlainString(),
            percent(occupied,available),available==0?null:ratio(revenue,occupied),ratio(revenue,available));
    }

    static ArrivalRates rates(long confirmed,long cancelled,long missed) {
        long eligible=confirmed-cancelled;
        return new ArrivalRates(confirmed,cancelled,eligible,missed,percent(cancelled,confirmed),percent(missed,eligible));
    }

    List<HotelDay> days(ReportScope scope) {
        return scope.query(db,ReportScope.NIGHTS+"""
            , capacity as (
                select t.hotel_id,n.stay_date,sum(n.total) active,sum(n.blocked) blocked
                from nightly_inventory n join room_type t on t.id=n.type_id join scope h on h.id=t.hotel_id
                where n.stay_date>=:start and n.stay_date<:end
                group by t.hotel_id,n.stay_date
            ), usage as (
                select hotel_id,stay_date,count(*) occupied,sum(net) revenue from nights
                where occupied and stay_date>=:start and stay_date<:end and arrival<:end and departure>:start
                group by hotel_id,stay_date
            )
            select h.id,h.name,h.city,stay_date,active,blocked,occupied,coalesce(revenue,0) revenue
            from capacity full join usage using(hotel_id,stay_date)
            join scope h on h.id=hotel_id order by stay_date,h.name,h.id
            """).query((rs,i)->new HotelDay(rs.getObject("id",UUID.class),rs.getString("name"),rs.getString("city"),
                rs.getObject("stay_date",LocalDate.class),performance(rs.getLong("active"),rs.getLong("blocked"),
                rs.getLong("occupied"),rs.getBigDecimal("revenue")))).list();
    }

    List<ArrivalDay> arrivals(ReportScope scope) {
        return scope.query(db,"""
            select s.arrival,count(*) confirmed,count(*) filter(where s.state='CANCELLED') cancelled,
                   count(*) filter(where s.state='NO_SHOW') missed
            from booked_stay s join scope h on h.id=s.hotel_id
            where s.arrival>=:start and s.arrival<:end and exists (
                select from booking_history b where b.booking_id=s.booking_id and b.next_state='CONFIRMED')
            group by s.arrival order by s.arrival
            """).query((rs,i)->new ArrivalDay(rs.getObject("arrival",LocalDate.class),
                rates(rs.getLong("confirmed"),rs.getLong("cancelled"),rs.getLong("missed")))).list();
    }

    static Performance combined(List<HotelDay> days) {
        long active=0,blocked=0,occupied=0;
        var revenue=BigDecimal.ZERO;
        for(var day:days) {
            var m=day.metrics();
            active+=m.active();
            blocked+=m.blocked();
            occupied+=m.occupied();
            revenue=revenue.add(new BigDecimal(m.occupiedRevenue()));
        }
        return performance(active,blocked,occupied,revenue);
    }

    static ArrivalRates combinedArrivals(List<ArrivalDay> days) {
        long confirmed=0,cancelled=0,missed=0;
        for(var day:days) {
            confirmed+=day.rates().confirmed();
            cancelled+=day.rates().cancelled();
            missed+=day.rates().missed();
        }
        return rates(confirmed,cancelled,missed);
    }
}
