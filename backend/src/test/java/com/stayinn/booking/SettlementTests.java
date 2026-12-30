package com.stayinn.booking;

import java.math.BigDecimal;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettlementTests {
    @Test void cutoffAndPaidFirstNight() {
        var noon=LocalDate.of(2027,1,1).atTime(12,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        var cutoff=noon.minusSeconds(86400);
        var first=new BigDecimal("2240.00").add(new BigDecimal("3360.00"));
        var paid=new BigDecimal("9000.00");
        var net=new BigDecimal("5000.00");
        assertEquals(paid,Cancellation.calculate(cutoff.minusSeconds(1),noon,first,net,paid).refund());
        for(var now:new Instant[]{cutoff,cutoff.plusSeconds(1),noon}) {
            assertEquals("3400.00",Cancellation.calculate(now,noon,first,net,paid).refund().toString());
            assertEquals(first,Cancellation.calculate(now,noon,first,net,BigDecimal.ZERO).due());
        }
        assertEquals("1350.00",Settlement.commission(paid,new BigDecimal("15")).toString());
    }
}
