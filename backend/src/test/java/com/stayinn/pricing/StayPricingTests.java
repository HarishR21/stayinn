package com.stayinn.pricing;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static com.stayinn.pricing.StayPricing.calculate;
import static org.junit.jupiter.api.Assertions.*;

class StayPricingTests {
    final LocalDate friday = LocalDate.of(2027,1,8), sunday = friday.plusDays(2);
    final BigDecimal base = new BigDecimal("6000"), zero = BigDecimal.ZERO;

    @Test void threeNightExample() {
        var total = zero;
        var gst = zero;
        int[] sold = {9,8,4}, discounts = {414,360,270};
        for (int i=0;i<3;i++) {
            var night = calculate(friday.minusDays(2),friday,friday.plusDays(i),base,null,
                10,sold[i],BigDecimal.valueOf(discounts[i]));
            gst = gst.add(night.gst());
            total = total.add(night.total());
        }
        assertEquals("2852.28",gst.toPlainString());
        assertEquals("22688.28",total.toPlainString());
    }

    @Test void strictSalesAndArrivalBoundaries() {
        assertEquals("5409.60",calculate(friday,friday,friday,base,new BigDecimal("3500"),10,9,zero).total().toString());
        for (int days=0;days<=3;days++) {
            var today = sunday.minusDays(days);
            assertEquals(days<3?"5400.00":"6000.00",calculate(today,sunday,sunday,base,null,10,4,zero).net().toString());
            for (int sold : new int[]{5,8})
                assertEquals("6000.00",calculate(today,sunday,sunday,base,null,10,sold,zero).net().toString());
        }
        assertEquals("6000.00",calculate(sunday,sunday,sunday,base,null,8,6,zero).net().toString());
        assertThrows(IllegalArgumentException.class,()->calculate(sunday,sunday,sunday,base,null,0,0,zero));
    }

    @Test void taxAfterDiscountAndRounding() {
        for (String amount : new String[]{"7499.99","7499.995","7500","8000"}) {
            var night = calculate(sunday,sunday,sunday,new BigDecimal(amount),null,10,5,
                amount.equals("8000")?new BigDecimal("1000"):zero);
            assertEquals(switch(amount) {
                case "7499.99" -> "900.00";
                case "8000" -> "840.00";
                default -> "1350.00";
            },night.gst().toString());
        }
    }
}
