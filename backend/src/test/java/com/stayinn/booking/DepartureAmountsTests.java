package com.stayinn.booking;

import com.stayinn.search.StayOptions.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DepartureAmountsTests {
    @Test void inclusiveBoundaryAndRetainedNights() {
        var start=LocalDate.of(2027,1,10);
        var end=start.plusDays(5);
        var lines=start.datesUntil(end).map(d->new NightPrice(d,"1200.00",null,"0","0","0",
            "1200.00","200.00","1000.00",12,"120.00","1120.00")).toList();
        var room=new RoomOption(null,"Suite",List.of(),"5600.00","600.00",lines);
        var quote=new StayQuote(null,null,start,end,List.of(room),"5600.00","600.00");
        for(var zone:List.of("Asia/Kolkata","America/New_York")) {
            var cutoff=start.plusDays(2).atTime(11,0).atZone(ZoneId.of(zone));
            var early=DepartureAmounts.calculate(quote,cutoff);
            assertEquals("3360.00",early.total().toPlainString());
            assertEquals(3,early.nights().size());
            assertEquals("120.00",early.nights().getFirst().gst());
            var later=DepartureAmounts.calculate(quote,cutoff.plusSeconds(1));
            assertEquals("2240.00",later.total().toPlainString());
            assertEquals(2,later.nights().size());
            assertEquals("2000.00",later.net().toPlainString());
            assertEquals(end,DepartureAmounts.end(start,end,cutoff.plusDays(6)));
            assertEquals(start.plusDays(1),DepartureAmounts.end(start,end,cutoff.minusDays(2).plusHours(1)));
        }
    }
}
