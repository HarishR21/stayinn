package com.stayinn.booking;

import com.stayinn.search.StayOptions.StayQuote;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

record DepartureAmounts(LocalDate usedUntil,List<UnusedNight> nights,BigDecimal net,BigDecimal total) {
    public record UnusedNight(LocalDate date,String net,String gst,String total) {}

    static LocalDate end(LocalDate arrival,LocalDate departure,ZonedDateTime now) {
        LocalDate first=now.toLocalDate();
        if(now.toLocalTime().isAfter(LocalTime.of(11,0))) first=first.plusDays(1);
        return first.isAfter(departure)?departure:first.isBefore(arrival)?arrival:first;
    }

    static DepartureAmounts calculate(StayQuote quote,ZonedDateTime now) {
        var until=end(quote.checkIn(),quote.checkOut(),now);
        var zero=new BigDecimal("0.00");
        var totals=new TreeMap<LocalDate,BigDecimal>();
        var nets=new HashMap<LocalDate,BigDecimal>();
        for(var room:quote.rooms()) for(var night:room.nights()) {
            if(night.date().isBefore(until)) continue;
            totals.merge(night.date(),new BigDecimal(night.total()),BigDecimal::add);
            nets.merge(night.date(),new BigDecimal(night.net()),BigDecimal::add);
        }
        var nights=new ArrayList<UnusedNight>();
        totals.forEach((date,total)->{
            var net=nets.get(date);
            nights.add(new UnusedNight(date,net.toPlainString(),total.subtract(net).toPlainString(),total.toPlainString()));
        });
        return new DepartureAmounts(until,nights,nets.values().stream().reduce(zero,BigDecimal::add),
            totals.values().stream().reduce(zero,BigDecimal::add));
    }
}
