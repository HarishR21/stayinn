package com.stayinn.pricing;

import com.stayinn.auth.AuthFailure;
import com.stayinn.hotel.InventoryManagement;
import com.stayinn.inventory.NightlyStock;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class NightlyRates {
    private final InventoryManagement access;
    private final NightlyStock stock;
    private final JdbcClient db;
    private final Clock clock;

    public record RateNight(LocalDate date,String price,boolean overridden) {}
    public record RatePreview(long version,long rateVersion,String basePrice,List<RateNight> nights) {}
    private record RateType(BigDecimal basePrice,long rateVersion) {}
    private record Range(long version,RateType type,Map<LocalDate,BigDecimal> overrides) {}

    public static BigDecimal startingPrice(BigDecimal base,BigDecimal override) {
        return override==null ? base : override;
    }

    private Range range(UUID actor,UUID type,LocalDate start,LocalDate end,Long version) {
        UUID hotel=db.sql("select hotel_id from room_type where id=?").param(type)
            .query(UUID.class).optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        var property=access.property(actor,hotel,version);
        if (version!=null) stock.lock(hotel,List.of(type));
        RateRules.interval(stock.today(property.zone()),start,end);
        var roomType=db.sql("select base_price,rate_version from room_type where id=? and hotel_id=?")
            .params(type,hotel).query(RateType.class).single();
        Map<LocalDate,BigDecimal> overrides=new HashMap<>();
        db.sql("select stay_date,price from price_override where type_id=? and stay_date>=? and stay_date<?")
            .params(type,start,end).query(rs->{
                while (rs.next()) overrides.put(rs.getObject(1,LocalDate.class),rs.getBigDecimal(2));
                return true;
            });
        return new Range(property.version(),roomType,overrides);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public RatePreview preview(UUID actor,UUID type,LocalDate start,LocalDate end) {
        var range=range(actor,type,start,end,null);
        var base=range.type.basePrice;
        var nights=start.datesUntil(end).map(date->{
            var override=range.overrides.get(date);
            return new RateNight(date,startingPrice(base,override).toPlainString(),override!=null);
        }).toList();
        return new RatePreview(range.version,range.type.rateVersion,base.toPlainString(),nights);
    }
}
