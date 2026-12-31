package com.stayinn.inventory;

import com.stayinn.hotel.InventoryManagement;
import com.stayinn.inventory.PhysicalRooms.ManagedRoom;
import com.stayinn.pricing.NightlyRates;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class Availability {
    private final InventoryManagement access;
    private final PhysicalRooms rooms;
    private final NightlyStock stock;
    private final RoomSchedule schedule;
    private final JdbcClient db;

    public record CalendarNight(LocalDate date,int total,int blocked,int sellable,int held,int sold,
                                int free,boolean soldOut,String price,boolean overridden) {}
    public record CalendarRow(UUID id,String name,boolean active,String basePrice,long rateVersion,List<CalendarNight> nights) {}
    public record ScheduledBlock(UUID roomId,String number,UUID typeId,LocalDate starts,LocalDate ends,String reason) {}
    public record AvailabilityCalendar(String hotelName,String status,String zone,LocalDate today,
        LocalDate horizonEnd,long version,List<CalendarRow> types,List<ManagedRoom> rooms,List<ScheduledBlock> blocks) {}

    @Transactional
    public AvailabilityCalendar calendar(UUID actor,UUID hotel) {
        var property=access.property(actor,hotel,null,true);
        var ids=db.sql("select id from room_type where hotel_id=? order by id").param(hotel).query(UUID.class).list();
        if (!ids.isEmpty()) stock.lock(hotel,ids);
        var today=stock.today(property.zone());
        // A read at midnight or after an overdue hold must not depend on the next sweep.
        stock.ensureHorizon(hotel,today);
        for (UUID type:ids) schedule.expire(type);
        Map<UUID,CalendarRow> rows=new LinkedHashMap<>();
        db.sql("""
            select t.id,t.name,t.active,t.base_price,t.rate_version,p.price,n.stay_date,n.total,n.blocked,n.held,n.sold
            from room_type t join nightly_inventory n on n.type_id=t.id
            left join price_override p on p.type_id=n.type_id and p.stay_date=n.stay_date
            where t.hotel_id=? and n.stay_date>=? and n.stay_date<?
            order by lower(t.name),t.id,n.stay_date
            """).params(hotel,today,today.plusDays(30)).query(rs->{
                while (rs.next()) {
                    UUID id=rs.getObject("id",UUID.class);
                    var base=rs.getBigDecimal("base_price");
                    var override=rs.getBigDecimal("price");
                    if (!rows.containsKey(id)) rows.put(id,new CalendarRow(id,rs.getString("name"),
                        rs.getBoolean("active"),base.toPlainString(),rs.getLong("rate_version"),new ArrayList<>()));
                    int total=rs.getInt("total"),blocked=rs.getInt("blocked"),held=rs.getInt("held"),sold=rs.getInt("sold");
                    int sellable=total-blocked,free=sellable-held-sold;
                    rows.get(id).nights.add(new CalendarNight(rs.getObject("stay_date",LocalDate.class),
                        total,blocked,sellable,held,sold,free,free==0,
                        NightlyRates.startingPrice(base,override).toPlainString(),override!=null));
                }
                return true;
            });
        return new AvailabilityCalendar(property.name(),property.status(),property.zone(),today,today.plusDays(180),
            property.version(),List.copyOf(rows.values()),rooms.rooms(hotel),db.sql("""
                select b.room_id,r.number,r.type_id,b.starts,b.ends,b.reason
                from room_block b join physical_room r on r.id=b.room_id
                where r.hotel_id=? and b.released_at is null and b.ends>?
                order by b.starts,r.number
                """).params(hotel,today).query(ScheduledBlock.class).list());
    }
}
