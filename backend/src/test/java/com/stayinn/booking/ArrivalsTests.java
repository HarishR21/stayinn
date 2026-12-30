package com.stayinn.booking;

import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ArrivalsTests {
    @Test void localWindow() {
        var arrival=LocalDate.of(2026,12,30);
        for(String zone: new String[]{"Asia/Kolkata","America/New_York","Pacific/Auckland"}) {
            var noon=arrival.atTime(12,0).atZone(ZoneId.of(zone)).toInstant();
            var end=arrival.atTime(23,59).atZone(ZoneId.of(zone)).toInstant();
            assertFalse(Arrivals.open(arrival,zone,noon.minusSeconds(1)));
            assertTrue(Arrivals.open(arrival,zone,noon));
            assertTrue(Arrivals.open(arrival,zone,end.minusSeconds(1)));
            assertFalse(Arrivals.open(arrival,zone,end));
            assertFalse(Arrivals.open(arrival,zone,noon.minusSeconds(86400)));
            assertFalse(Arrivals.open(arrival,zone,noon.plusSeconds(86400)));
        }
    }
}
