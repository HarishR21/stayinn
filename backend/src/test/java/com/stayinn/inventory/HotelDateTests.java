package com.stayinn.inventory;

import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HotelDateTests {
    @Test void localMidnightLeapDayAndYearBoundary() {
        var clock=Clock.fixed(Instant.parse("2028-02-28T18:30:00Z"),ZoneOffset.UTC);
        var stock=new NightlyStock(null,clock,null);
        assertEquals(LocalDate.of(2028,2,29),stock.today("Asia/Kolkata"));
        assertEquals(LocalDate.of(2028,2,28),stock.today("America/New_York"));
        var december=Clock.fixed(Instant.parse("2026-12-31T18:29:59Z"),ZoneOffset.UTC);
        assertEquals(LocalDate.of(2026,12,31),new NightlyStock(null,december,null).today("Asia/Kolkata"));
        assertEquals(LocalDate.of(2027,1,1),new NightlyStock(null,Clock.offset(december,Duration.ofSeconds(1)),null).today("Asia/Kolkata"));
    }
}
