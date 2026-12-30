package com.stayinn.booking;

import com.stayinn.search.StayOptions.StayQuote;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MoveTests {
    private final LocalDate start=LocalDate.of(2028,2,27);

    private StayQuote quote(int shift,int nights) {
        return new StayQuote(null,null,start.plusDays(shift),start.plusDays(shift+nights),List.of(),"0.00","0.00");
    }

    @Test void incrementalNightsEqualSetDifferenceAcrossLeapDay() {
        for(int nights=1;nights<=30;nights++) {
            var old=quote(0,nights);
            var original=old.checkIn().datesUntil(old.checkOut()).toList();
            for(int shift=-32;shift<=32;shift++) {
                if(shift==0) continue;
                var proposed=quote(shift,nights);
                var range=BookingInventory.additional(old,proposed);
                assertEquals(proposed.checkIn().datesUntil(proposed.checkOut()).filter(d->!original.contains(d)).toList(),
                    range.start().datesUntil(range.end()).toList());
            }
        }
    }
}
