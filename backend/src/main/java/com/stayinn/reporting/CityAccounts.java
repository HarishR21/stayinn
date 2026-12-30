package com.stayinn.reporting;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CityAccounts {
    private final JdbcClient db;

    public record Financials(String gross,String discount,String occupiedRevenue,String retained,String revenue,
                             String gst,String refunds,String refunded,String receivable,String commission,String payout) {}
    public record CityRevenue(UUID cityId,String city,String state,Financials amounts) {}

    // Round cumulative commission before slicing dates. The daily differences sum to the booking's
    // rounded commission even when several rooms, dates or independent report windows share a cent.
    private static final String SQL=ReportScope.NIGHTS+"""
        , terminal as (
            select s.booking_id,s.hotel_id,s.due,
                case when s.state='NO_SHOW' then (s.no_show_at at time zone s.zone)::date
                     else (b.occurred_at at time zone s.zone)::date end charge_day
            from booked_stay s join scope h on h.id=s.hotel_id
            join booking_history b on b.booking_id=s.booking_id and b.version=s.version
            where s.state in ('CANCELLED','NO_SHOW') and s.retained_net>0
        ), recognized as (
            select n.booking_id,n.hotel_id,n.commission_rate,n.occupied,n.subtotal,n.discount,n.net,n.gst,
                case when occupied then stay_date
                     when n.state='CHECKED_OUT' and n.checkout_refund=0 then (n.checked_out_at at time zone n.zone)::date
                     when n.stay_date=n.arrival then t.charge_day end recognized_on
            from nights n left join terminal t on t.booking_id=n.booking_id
        ), daily as (
            select booking_id,hotel_id,recognized_on,commission_rate,sum(subtotal) gross,sum(discount) discount,
                   sum(net) revenue,sum(gst) gst,sum(case when occupied then net else 0 end) occupied
            from recognized where recognized_on<:end
            group by booking_id,hotel_id,recognized_on,commission_rate
        ), running as (
            select d.*,sum(revenue) over(partition by booking_id order by recognized_on) cumulative from daily d
        ), sales as (
            select hotel_id,sum(gross) gross,sum(discount) discount,sum(revenue) revenue,sum(gst) gst,
                   sum(occupied) occupied,sum(round(cumulative*commission_rate/100,2)
                   -round((cumulative-revenue)*commission_rate/100,2)) commission
            from running where recognized_on>=:start group by hotel_id
        ), outstanding as (
            select hotel_id,sum(due) due from terminal where charge_day>=:start and charge_day<:end group by hotel_id
        ), returns as (
            select s.hotel_id,(r.created_at at time zone s.zone)::date refund_day,r.amount,r.status='PROCESSED' paid
            from payment_refund r join payment_receipt p using(payment_id)
            join booked_stay s on s.booking_id=p.booking_id join scope h on h.id=s.hotel_id
            union all
            select s.hotel_id,(d.paid_at at time zone s.zone)::date,d.amount,true
            from desk_refund d join booked_stay s using(booking_id) join scope h on h.id=s.hotel_id
        ), refunds as (
            select hotel_id,sum(amount) committed,sum(amount) filter(where paid) paid
            from returns where refund_day>=:start and refund_day<:end group by hotel_id
        )
        select h.city_id,h.city,h.state,sum(s.gross) gross,sum(s.discount) discount,sum(s.occupied) occupied,
               sum(s.revenue-s.occupied) retained,sum(s.revenue) revenue,sum(s.gst) gst,sum(r.committed) refunds,
               sum(r.paid) refunded,sum(o.due) receivable,sum(s.commission) commission,sum(s.revenue-s.commission) payout
        from scope h left join sales s on s.hotel_id=h.id left join outstanding o on o.hotel_id=h.id
        left join refunds r on r.hotel_id=h.id
        group by h.city_id,h.city,h.state order by h.city,h.state,h.city_id
        """;

    private static String money(BigDecimal value) {
        return value==null?"0.00":value.setScale(2).toPlainString();
    }

    List<CityRevenue> cities(ReportScope scope) {
        return scope.query(db,SQL).query((rs,i)->new CityRevenue(rs.getObject("city_id",UUID.class),
            rs.getString("city"),rs.getString("state"),new Financials(
                money(rs.getBigDecimal("gross")),money(rs.getBigDecimal("discount")),
                money(rs.getBigDecimal("occupied")),money(rs.getBigDecimal("retained")),
                money(rs.getBigDecimal("revenue")),money(rs.getBigDecimal("gst")),
                money(rs.getBigDecimal("refunds")),money(rs.getBigDecimal("refunded")),
                money(rs.getBigDecimal("receivable")),money(rs.getBigDecimal("commission")),money(rs.getBigDecimal("payout"))))).list();
    }

    private static String sum(List<CityRevenue> rows,Function<Financials,String> field) {
        return money(rows.stream().map(CityRevenue::amounts).map(field).map(BigDecimal::new)
            .reduce(BigDecimal.ZERO,BigDecimal::add));
    }

    static Financials combined(List<CityRevenue> rows) {
        return new Financials(sum(rows,Financials::gross),sum(rows,Financials::discount),
            sum(rows,Financials::occupiedRevenue),sum(rows,Financials::retained),sum(rows,Financials::revenue),
            sum(rows,Financials::gst),sum(rows,Financials::refunds),sum(rows,Financials::refunded),
            sum(rows,Financials::receivable),sum(rows,Financials::commission),sum(rows,Financials::payout));
    }
}
