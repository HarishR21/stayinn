package com.stayinn.pricing;

import java.math.BigDecimal;
import java.time.*;
import static java.math.RoundingMode.HALF_UP;

public final class StayPricing {
    private StayPricing() {}

    public record Night(BigDecimal start, BigDecimal weekend, BigDecimal surcharge, BigDecimal reduction,
                        BigDecimal discount, BigDecimal net, BigDecimal gst) {
        public BigDecimal total() { return net.add(gst); }
        public BigDecimal subtotal() { return start.add(weekend).add(surcharge).subtract(reduction); }
        public int gstPercent() { return band(net); }
    }

    // Stock is measured before the entire request. Holds affect availability only.
    public static Night calculate(LocalDate today, LocalDate arrival, LocalDate date,
                                  BigDecimal base, BigDecimal override, int sellable, int sold,
                                  BigDecimal discount) {
        if (sellable <= 0 || sold < 0 || sold > sellable) throw new IllegalArgumentException();
        var start = NightlyRates.startingPrice(base, override);
        var weekend = switch (date.getDayOfWeek()) {
            case FRIDAY, SATURDAY -> start.multiply(new BigDecimal("0.20"));
            default -> BigDecimal.ZERO;
        };
        var amount = start.add(weekend);
        var surcharge = sold * 5L > sellable * 4L ? amount.multiply(new BigDecimal("0.15")) : BigDecimal.ZERO;
        amount = amount.add(surcharge);
        var reduction = !arrival.isAfter(today.plusDays(2)) && sold * 2L < sellable
            ? amount.multiply(new BigDecimal("0.10")) : BigDecimal.ZERO;
        return settle(start,weekend,surcharge,reduction,discount);
    }

    public static Night settle(BigDecimal start,BigDecimal weekend,BigDecimal surcharge,BigDecimal reduction,
                               BigDecimal discount) {
        var amount=start.add(weekend).add(surcharge).subtract(reduction);
        if (discount.signum() < 0 || discount.compareTo(amount) > 0) throw new IllegalArgumentException();
        var net = amount.subtract(discount).setScale(2, HALF_UP);
        var rate = BigDecimal.valueOf(band(net),2);
        return new Night(start, weekend, surcharge, reduction, discount, net,
            net.multiply(rate).setScale(2, HALF_UP));
    }

    private static int band(BigDecimal net) { return net.compareTo(new BigDecimal("7500")) < 0 ? 12 : 18; }
}
