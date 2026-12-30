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
            schedule.verify(type,date,count);
            db.sql("update nightly_inventory set total=? where type_id=? and stay_date>=? and total<>?")
                .params(count,type,date,count).update();
        }
    }

    public void ensureHorizon(UUID hotel,String zone) {
        ensureHorizon(hotel,today(zone));
    }

    void ensureHorizon(UUID hotel,LocalDate today) {
        db.sql("""
            with missing as (
                select t.id,cast(:today as date)+d as night
                from room_type t cross join generate_series(0,179) d
                where t.hotel_id=:hotel and not exists (
                    select from nightly_inventory n where n.type_id=t.id and n.stay_date=cast(:today as date)+d)
            )
            insert into nightly_inventory(type_id,stay_date,total,blocked,held,sold)
            select m.id,m.night,
                (select count(*) from physical_room where type_id=m.id and active),
                (select count(distinct r.id) from physical_room r join room_block b on b.room_id=r.id
                 where r.type_id=m.id and r.active and b.released_at is null and b.starts<=m.night and b.ends>m.night),
                c.held,c.sold
            from missing m cross join lateral (
                select count(*) filter(where hold_until is not null) held,
                       count(*) filter(where hold_until is null) sold
                from room_commitment where type_id=m.id and released_at is null
                    and arrival<=m.night and departure>m.night
            ) c
            on conflict (type_id,stay_date) do nothing
            """).param("today",today).param("hotel",hotel).update();
    }

    void recountBlocks(UUID type,LocalDate start,LocalDate end) {
        db.sql("""
            update nightly_inventory n set blocked=(
                select count(distinct r.id) from physical_room r join room_block b on b.room_id=r.id
                where r.type_id=n.type_id and r.active and b.released_at is null
                  and b.starts<=n.stay_date and b.ends>n.stay_date)
            where type_id=? and stay_date>=? and stay_date<?
            """).params(type,start,end).update();
    }
}
