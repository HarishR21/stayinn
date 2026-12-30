package com.stayinn.inventory;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.auth.AuthFailure;
import com.stayinn.hotel.InventoryManagement;
import jakarta.validation.constraints.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class Maintenance {
    private final JdbcClient db;
    private final Clock clock;
    private final InventoryManagement access;
    private final NightlyStock stock;
    private final RoomSchedule schedule;

    public record BlockRequest(@NotNull @PositiveOrZero Long version,@NotNull LocalDate starts,
        @NotNull LocalDate ends,@NotBlank @Size(min=5,max=500) String reason) {
        public BlockRequest { if (reason!=null) reason=reason.strip(); }
        @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }
    }

    private record Room(UUID typeId,boolean active) {}
    private record Target(UUID type,boolean active,LocalDate today) {}
    private static AuthFailure missing() { return new AuthFailure(404,"RESOURCE_NOT_FOUND"); }

    private Target target(UUID actor,UUID room,Long version,boolean write) {
        UUID hotel=db.sql("select hotel_id from physical_room where id=?").param(room)
            .query(UUID.class).optional().orElseThrow(Maintenance::missing);
        var property=access.property(actor,hotel,version,write);
        // Read the current type only after serializing with room transfers.
        var current=db.sql("select type_id,active from physical_room where hotel_id=? and id=?")
            .params(hotel,room).query(Room.class).optional().orElseThrow(Maintenance::missing);
        if (write) stock.lock(hotel,List.of(current.typeId));
        LocalDate today=stock.today(property.zone());
        if (write) {
            stock.ensureHorizon(hotel,today);
            schedule.expire(current.typeId);
        }
        return new Target(current.typeId,current.active,today);
    }

    @Transactional
    public UUID block(UUID actor,UUID room,BlockRequest request) {
        var target=target(actor,room,request.version,true);
        if (!target.active) throw new AuthFailure(409,"ROOM_INACTIVE");
        LocalDate start=request.starts,end=request.ends;
        if (start.isBefore(target.today) || !end.isAfter(start) || end.isAfter(target.today.plusDays(180)))
            throw new AuthFailure(400,"BLOCK_DATES");
        var overlap=db.sql("""
            select n.stay_date from nightly_inventory n join room_block b
              on b.starts<=n.stay_date and b.ends>n.stay_date
            where n.type_id=? and b.room_id=? and b.released_at is null
              and n.stay_date>=? and n.stay_date<? order by n.stay_date
            """).params(target.type,room,start,end).query(LocalDate.class).list();
        if (!overlap.isEmpty()) throw new MaintenanceConflict("BLOCK_OVERLAP",overlap,List.of());

        UUID id=UUID.randomUUID();
        db.sql("""
            insert into room_block(id,room_id,starts,ends,reason,actor_id,created_at)
            values (?,?,?,?,?,?,?)
            """).params(id,room,start,end,request.reason,actor,Timestamp.from(clock.instant())).update();
        schedule.checkBlock(target.type,room,target.today,start,end);
        stock.recountBlocks(target.type,start,end);
        return id;
    }

    public record BlockHistory(UUID id,LocalDate starts,LocalDate ends,String reason,Instant createdAt,
                               Instant releasedAt,LocalDate releaseFrom,String status) {}

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public List<BlockHistory> history(UUID actor,UUID room) {
        var today=target(actor,room,null,false).today;
        return db.sql("""
            select id,starts,ends,reason,created_at,released_at,release_from,
              case when released_at is not null then 'RELEASED'
                   when ends<=? then 'COMPLETED' when starts>? then 'SCHEDULED' else 'ONGOING' end status
            from room_block where room_id=? order by starts desc,created_at desc,id
            """).params(today,today,room).query(BlockHistory.class).list();
    }

    private record Interval(LocalDate starts,LocalDate ends,boolean released) {}

    @Transactional
    public void release(UUID actor,UUID block) {
        UUID room=db.sql("select room_id from room_block where id=?").param(block)
            .query(UUID.class).optional().orElseThrow(Maintenance::missing);
        var target=target(actor,room,null,true);
        var interval=db.sql("""
            select starts,ends,released_at is not null as released from room_block where id=? for update
            """).param(block).query(Interval.class).single();
        if (interval.released) return;
        if (!interval.ends.isAfter(target.today)) throw new AuthFailure(409,"BLOCK_ENDED");
        LocalDate from=interval.starts.isAfter(target.today) ? interval.starts : target.today;
        db.sql("update room_block set released_at=?,released_by=?,release_from=? where id=?")
            .params(Timestamp.from(clock.instant()),actor,from,block).update();
        stock.recountBlocks(target.type,from,interval.ends);
    }
}
