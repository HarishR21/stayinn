package com.stayinn.inventory;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.RoomSchedule.*;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StayCapacity {
    private final JdbcClient db;

    // Types own disjoint physical rooms. Compute the maximum simultaneous demand
    // once per type, retaining even indirect conflicts with provisional stays.
    private final RoomSchedule schedule;

    public Map<UUID,Integer> capacities(Map<UUID,Integer> limits,LocalDate start,LocalDate end,UUID exclude,
                                        java.time.Instant now) {
        var result = new HashMap<UUID,Integer>();
        if (limits.isEmpty()) return result;
        var rooms = new HashMap<UUID,List<UUID>>();
        var blocks = new HashMap<UUID,List<Interval>>();
        var stays = new HashMap<UUID,List<Stay>>();
        db.sql("select type_id,id from physical_room where active and type_id in (:ids) order by id")
            .param("ids",limits.keySet()).query((rs,i) -> rooms.computeIfAbsent(rs.getObject(1,UUID.class),
                k -> new ArrayList<>()).add(rs.getObject(2,UUID.class))).list();
        db.sql("""
            select type_id,room_id,starts,ends from room_block join physical_room r on r.id=room_id
            where type_id in (:ids) and released_at is null
            """).param("ids",limits.keySet()).query((rs,i) -> blocks.computeIfAbsent(rs.getObject(1,UUID.class),
                k -> new ArrayList<>()).add(new Interval(rs.getObject(2,UUID.class),
                    rs.getObject(3,LocalDate.class),rs.getObject(4,LocalDate.class)))).list();
        db.sql("""
            select type_id,id,room_id,arrival,departure,fixed from room_commitment
            where type_id in (:ids) and released_at is null
              and (hold_until is null or hold_until>:now)
              and (cast(:exclude as uuid) is null or booking_id is distinct from :exclude) order by fixed desc,arrival,id
            """).param("now",java.sql.Timestamp.from(now)).param("exclude",exclude).param("ids",limits.keySet())
            .query((rs,i) -> stays.computeIfAbsent(rs.getObject(1,UUID.class),
                k -> new ArrayList<>()).add(new Stay(rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),
                    rs.getObject(4,LocalDate.class),rs.getObject(5,LocalDate.class),0,0,rs.getBoolean(6)))).list();
        var alternatives=schedule.replacements(limits.keySet(),now);
        limits.forEach((id,limit) -> {
            var schedule = new ArrayList<>(stays.getOrDefault(id,List.of()));
            for (int count=1;count<=limit;count++) {
                schedule.add(new Stay(null,null,start,end,0,0,false));
                try {
                    RoomSchedule.allocate(rooms.getOrDefault(id,List.of()),blocks.getOrDefault(id,List.of()),schedule);
                    RoomSchedule.verifyPlans(rooms.getOrDefault(id,List.of()),blocks.getOrDefault(id,List.of()),
                        schedule,alternatives.get(id));
                    result.put(id,count);
                } catch (AuthFailure unavailable) {
                    break;
                }
            }
        });
        return result;
    }
}
