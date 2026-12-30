package com.stayinn.coupon;

import com.stayinn.auth.AuthFailure;
import com.stayinn.pricing.StayPricing;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.stayinn.coupon.CouponTerms.Kind.*;

class DiscountTests {
    LocalDate date=LocalDate.of(2027,1,8);
    Instant now=Instant.parse("2027-01-01T00:00:00Z");
    CouponTerms flat(String amount) { return new CouponTerms(FLAT,amount,null,null,null,null,null,null,null); }
    Discount.Line line(int i,String amount) { return new Discount.Line(date.plusDays(i/2),i%2,new BigDecimal(amount)); }

    @Test void capAndPaise() {
        var percent=new CouponTerms(PERCENT,"20","500",null,null,null,null,null,null);
        assertEquals("[500.00]",Discount.allocate(percent,List.of(line(0,"4000"))).toString());
        assertEquals("[200.00, 300.00, 500.00]",Discount.allocate(flat("1000"),
            List.of(line(0,"2000"),line(1,"3000"),line(2,"5000"))).toString());
        assertEquals("[0.00, 0.00, 0.01]",Discount.allocate(flat("0.01"),
            List.of(line(2,"1"),line(1,"1"),line(0,"1"))).toString());
        assertEquals("[0.00, 0.01]",Discount.allocate(flat("0.01"),List.of(line(0,"1"),line(1,"2"))).toString());
        for (String amount:List.of("0","0.003","50.006")) {
            var lines=List.of(line(0,amount),line(1,amount));
            assertEquals(Discount.sum(lines),Discount.allocate(flat("200"),lines).stream().reduce(BigDecimal.ZERO,BigDecimal::add));
        }
        assertEquals("[0.006, 0.004]",Discount.allocate(flat("0.01"),List.of(line(0,"0.006"),line(1,"0.006"))).toString());
    }

    @Test void workedWeekend() {
        var terms=new CouponTerms(PERCENT,"5","1500",null,null,null,null,null,null);
        var shares=Discount.allocate(terms,List.of(line(0,"8280"),line(2,"7200"),line(4,"5400")));
        int[] sold={9,8,4};
        var total=BigDecimal.ZERO;
        for(int i=0;i<3;i++) total=total.add(StayPricing.calculate(date.minusDays(2),date,date.plusDays(i),
            new BigDecimal("6000"),null,10,sold[i],shares.get(i)).total());
        assertEquals("22688.28",total.toString());
    }

    @Test void boundaries() {
        var terms=new CouponTerms(PERCENT,"100","500","100",2,now,now.plusSeconds(1),2,1);
        terms.validate();
        var sum=BigDecimal.valueOf(100);
        terms.check(now,sum,2,1,0);
        assertThrows(AuthFailure.class,()->terms.check(now.minusNanos(1),sum,2,0,0));
        assertThrows(AuthFailure.class,()->terms.check(now.plusSeconds(1),sum,2,0,0));
        assertThrows(AuthFailure.class,()->terms.check(now,sum,1,0,0));
        assertThrows(AuthFailure.class,()->terms.check(now,new BigDecimal("99.99"),2,0,0));
        assertThrows(AuthFailure.class,()->terms.check(now,sum,2,2,0));
        assertThrows(AuthFailure.class,()->terms.check(now,sum,2,1,1));
        for (String amount:List.of("0","-1","1.000","1e2","10000000000000"))
            assertThrows(AuthFailure.class,()->flat(amount).validate());
        for (String code:List.of("a","ABC DEF","ABC,DEF","ßßß")) assertThrows(AuthFailure.class,()->CouponTerms.normalize(code));
        assertEquals("ABC_1-2",CouponTerms.normalize(" abc_1-2 "));
    }
}
