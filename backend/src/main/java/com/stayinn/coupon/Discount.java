package com.stayinn.coupon;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static java.math.RoundingMode.*;

public final class Discount {
    private Discount() {}
    public record Line(LocalDate date, int room, BigDecimal subtotal) {}
    private static final BigDecimal PAISA=new BigDecimal("0.01");

    public static BigDecimal sum(List<Line> lines) {
        return lines.stream().map(Line::subtotal).reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    public static List<BigDecimal> allocate(CouponTerms terms,List<Line> lines) {
        var subtotal=sum(lines);
        var value=CouponTerms.decimal(terms.amount());
        if (terms.kind()==CouponTerms.Kind.PERCENT)
            value=subtotal.multiply(value).movePointLeft(2).min(CouponTerms.decimal(terms.cap()));
        if (value.compareTo(subtotal)>=0) return lines.stream().map(Line::subtotal).toList();

        var remaining=value.setScale(2,HALF_UP).min(subtotal);
        var shares=new ArrayList<BigDecimal>();
        var remainders=new ArrayList<BigDecimal>();
        var order=new ArrayList<Integer>();
        for (var line:lines) {
            var product=remaining.multiply(line.subtotal());
            var share=product.divide(subtotal,2,DOWN);
            order.add(shares.size());
            shares.add(share);
            remainders.add(product.subtract(share.multiply(subtotal)));
        }
        order.sort(Comparator.<Integer,BigDecimal>comparing(remainders::get).reversed()
            .thenComparing(i->lines.get(i).date()).thenComparingInt(i->lines.get(i).room()));
        for (var share:shares) remaining=remaining.subtract(share);
        // Use whole paise first. Only fractional room-night headroom may remain near full coverage.
        for (boolean fractional:new boolean[]{false,true}) {
            for (int i:order) {
                if (remaining.signum()==0) return shares;
                var room=lines.get(i).subtotal().subtract(shares.get(i));
                if (!fractional && room.compareTo(PAISA)<0) continue;
                var extra=remaining.min(room).min(PAISA);
                shares.set(i,shares.get(i).add(extra));
                remaining=remaining.subtract(extra);
            }
        }
        return shares;
    }
}
