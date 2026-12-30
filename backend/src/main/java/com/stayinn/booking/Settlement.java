package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.search.StayOptions.StayQuote;
import java.math.*;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

record Settlement(BigDecimal subtotal,BigDecimal total,BigDecimal net,BigDecimal firstTotal,BigDecimal firstNet) {
    static Settlement from(StayQuote quote,BookingInput.Method method) {
        var zero=BigDecimal.ZERO.setScale(2);
        var subtotal=zero;
        var first=zero;
        var firstNet=zero;
        var net=zero;
        for (var room:quote.rooms()) for (var line:room.nights()) {
            subtotal=subtotal.add(new BigDecimal(line.subtotal()));
            net=net.add(new BigDecimal(line.net()));
            if (line.date().equals(quote.checkIn())) {
                first=first.add(new BigDecimal(line.total()));
                firstNet=firstNet.add(new BigDecimal(line.net()));
            }
        }
        var total=new BigDecimal(quote.totalPrice());
        if ((method==BookingInput.Method.ZERO_DUE)!=(total.signum()==0)) throw new AuthFailure(400,"PAYMENT_METHOD");
        return new Settlement(subtotal,total,net,first,firstNet);
    }

    static BigDecimal commission(BigDecimal net,BigDecimal rate) {
        return net.multiply(rate).movePointLeft(2).setScale(2,RoundingMode.HALF_UP);
    }

    void recordZero(JdbcClient db,UUID booking,Instant now) {
        if (total.signum()==0)
            db.sql("insert into booking_payment values (?,'SUCCESS',0,?)").params(booking,Timestamp.from(now)).update();
    }
}
