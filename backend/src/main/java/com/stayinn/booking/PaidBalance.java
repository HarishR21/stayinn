package com.stayinn.booking;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Snapshot of applied receipts. Late or duplicate captures are settled separately. */
record PaidBalance(List<Source> sources) {
    private static final BigDecimal ZERO=new BigDecimal("0.00");

    record Source(String paymentId,BigDecimal amount,BigDecimal committed) {
        BigDecimal remaining() { return amount.subtract(committed); }
    }

    BigDecimal collected() {
        return sources.stream().map(Source::amount).reduce(ZERO,BigDecimal::add);
    }

    BigDecimal committed() {
        return sources.stream().map(Source::committed).reduce(ZERO,BigDecimal::add);
    }

    BigDecimal available() { return collected().subtract(committed()); }

    List<Cancellation.RefundPortion> allocate(BigDecimal requested) {
        if(requested.signum()<0 || requested.compareTo(available())>0)
            throw new IllegalArgumentException("Refund exceeds available receipts");
        var result=new ArrayList<Cancellation.RefundPortion>();
        var left=requested;
        for(var source:sources) {
            if(left.signum()==0) break;
            var share=source.remaining().min(left);
            if(share.signum()==0) continue;
            result.add(new Cancellation.RefundPortion(source.paymentId,share.toPlainString()));
            left=left.subtract(share);
        }
        return List.copyOf(result);
    }
}
