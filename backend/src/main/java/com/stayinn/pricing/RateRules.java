package com.stayinn.pricing;

import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.time.LocalDate;

final class RateRules {
    private RateRules() {}

    static BigDecimal price(String amount) {
        if (amount==null || !amount.matches("[0-9]{1,13}([.][0-9]{1,2})?"))
            throw new AuthFailure(400,"INVALID_RATE");
        var price=new BigDecimal(amount).setScale(2);
        if (price.signum()<=0) throw new AuthFailure(400,"INVALID_RATE");
        return price;
    }

    static void interval(LocalDate today,LocalDate start,LocalDate end) {
        if (start.isBefore(today) || !end.isAfter(start) || end.isAfter(today.plusDays(180)))
            throw new AuthFailure(400,"RATE_DATES");
    }
}
