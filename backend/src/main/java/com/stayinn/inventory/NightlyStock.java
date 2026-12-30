package com.stayinn.inventory;

import java.time.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NightlyStock {
    private final JdbcClient db;
    private final Clock clock;
    private final RoomSchedule schedule;

    public LocalDate today(String zone) {
        return LocalDate.now(clock.withZone(ZoneId.of(zone)));
    }

    public void lock(UUID hotel,java.util.Collection<UUID> types) {
        var locked=db.sql("select id from room_type where hotel_id=:hotel and id in (:ids) order by id for update")
            .param("hotel",hotel).param("ids",types).query(UUID.class).list();
        if (locked.size()!=types.size()) throw new com.stayinn.auth.AuthFailure(404,"NOT_FOUND");
        db.sql("""
            select stay_date from nightly_inventory where type_id in (:ids)
            order by type_id,stay_date for update
            """).param("ids",types).query(LocalDate.class).list();
    }

    public void movable(UUID room,String zone) { schedule.movable(room,today(zone)); }

    public void refresh(UUID hotel,String zone,java.util.Collection<UUID> types) {
        LocalDate date=today(zone);
        ensureHorizon(hotel,zone);
        for (UUID type:types) {
            int count=db.sql("select count(*) from physical_room where type_id=? and active")
                .param(type).query(Integer.class).single();
            schedule.verify(type,date);
            if (db.sql("""
                select exists(select from nightly_inventory where type_id=? and stay_date>=?
                    and blocked+held+sold>?)
                """).params(type,date,count).query(Boolean.class).single()) throw RoomSchedule.conflict();
            db.sql("update nightly_inventory set total=? where type_id=? and stay_date>=? and total<>?")
                .params(count,type,date,count).update();
        }
    }

    public void ensureHorizon(UUID hotel,String zone) {
        LocalDate today=LocalDate.now(clock.withZone(ZoneId.of(zone)));
        db.sql("""
            insert into nightly_inventory(type_id,stay_date,total)
            select totals.type_id,cast(? as date)+offsets.n,totals.rooms
            from (select t.id type_id,count(r.id) as rooms from room_type t
                  left join physical_room r on r.type_id=t.id and r.active
                  where t.hotel_id=? group by t.id) totals
            cross join generate_series(0,179) offsets(n)
            on conflict (type_id,stay_date) do nothing
            """).params(today,hotel).update();
    }
}
