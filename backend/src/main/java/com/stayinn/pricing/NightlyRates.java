package com.stayinn.pricing;

import com.stayinn.auth.AuthFailure;
import com.stayinn.hotel.InventoryManagement;
import com.stayinn.inventory.NightlyStock;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class NightlyRates {
    private final InventoryManagement access;
    private final NightlyStock stock;
    private final JdbcClient db;
    private final JdbcTemplate batch;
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

    public record RateEdit(@NotNull @PositiveOrZero Long version,@NotNull @PositiveOrZero Long rateVersion,
                           @NotBlank String price,boolean confirmed) {
        @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }
    }

    private Range locked(UUID actor,UUID type,LocalDate start,LocalDate end,long version,long rateVersion) {
        var current=range(actor,type,start,end,version);
        if (current.type.rateVersion!=rateVersion) throw new AuthFailure(409,"RATE_STALE");
        return current;
    }

    // Persist the exact delta once. The corresponding write consumes only this revision's dates.
    private long record(UUID actor,UUID type,Range range,List<LocalDate> changed,BigDecimal next) {
        long revision=range.type.rateVersion+1;
        var now=Timestamp.from(clock.instant());
        var rows=changed.stream().map(date->new Object[]{type,revision,date,actor,now,
            range.type.basePrice,range.overrides.get(date),next}).toList();
        batch.batchUpdate("""
            insert into price_override_history(type_id,revision,stay_date,actor_id,occurred_at,
                base_price,previous_price,next_price) values (?,?,?,?,?,?,?,?)
            """,rows);
        db.sql("update room_type set rate_version=? where id=?").params(revision,type).update();
        return revision;
    }

    @Transactional
    public void set(UUID actor,UUID type,LocalDate start,LocalDate end,RateEdit edit) {
        var price=RateRules.price(edit.price);
        var current=locked(actor,type,start,end,edit.version,edit.rateVersion);
        var changed=start.datesUntil(end).filter(date->!price.equals(current.overrides.get(date))).toList();
        if (changed.isEmpty()) return;
        if (!edit.confirmed && changed.stream().anyMatch(current.overrides::containsKey))
            throw new AuthFailure(409,"RATE_CONFIRMATION");
        long revision=record(actor,type,current,changed,price);
        db.sql("""
            insert into price_override(type_id,stay_date,price)
            select type_id,stay_date,next_price from price_override_history where type_id=? and revision=?
            on conflict(type_id,stay_date) do update set price=excluded.price
            """).params(type,revision).update();
    }

    @Transactional
    public void remove(UUID actor,UUID type,LocalDate start,LocalDate end,long version,long rateVersion,
                       boolean confirmed) {
        var current=locked(actor,type,start,end,version,rateVersion);
        if (current.overrides.isEmpty()) return;
        if (!confirmed) throw new AuthFailure(409,"RATE_CONFIRMATION");
        record(actor,type,current,current.overrides.keySet().stream().sorted().toList(),null);
        db.sql("delete from price_override where type_id=? and stay_date>=? and stay_date<?")
            .params(type,start,end).update();
    }
}
