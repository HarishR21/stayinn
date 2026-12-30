package com.stayinn.inventory;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.RoomSchedule.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
@Transactional(propagation=Propagation.MANDATORY)
public class ArrivalRooms {
    private final JdbcClient db;
    private final NightlyStock stock;
    private final RoomSchedule schedule;
    public record NumberOption(UUID id,String number) {}
    public record RoomChoice(UUID commitmentId,String typeName,int adults,int children,
                             UUID suggested,List<NumberOption> options) {}
    record Reserved(UUID id,UUID typeId,String typeName,int adults,int children) {}

    // The caller already holds the booking lock. Earlier selections constrain later rows.
    public List<RoomChoice> plan(UUID hotel,UUID booking,List<UUID> prefix,Map<UUID,UUID> confirmed) {
        var rows=db.sql("""
            select c.id,c.type_id,t.name as type_name,c.adults,c.children from room_commitment c
            join room_type t on t.id=c.type_id where booking_id=? and released_at is null
            and move_id is null and hold_until is null and not fixed order by snapshot->>'position'
            """).param(booking).query(Reserved.class).list();
        if(rows.isEmpty() || prefix.size()>rows.size() || confirmed!=null && confirmed.size()!=rows.size())
            throw RoomSchedule.conflict();
        var plans=new TreeMap<UUID,Plan>();
        var types=rows.stream().map(Reserved::typeId).distinct().toList();
        stock.lock(hotel,types);
        for(var type:types) {
            schedule.expire(type);
            var ids=new HashSet<UUID>();
            for(var row:rows) if(type.equals(row.typeId)) ids.add(row.id);
            plans.put(type,new Plan(type,ids));
        }
        var choices=new ArrayList<RoomChoice>();
        for(var row:rows) {
            var plan=plans.get(row.typeId);
            if(confirmed!=null) {
                var room=confirmed.get(row.id);
                if(room==null) throw RoomSchedule.conflict();
                plan.pins.put(row.id,room);
                continue;
            }
            var preferred=plan.solve(row.id);
            var options=new ArrayList<NumberOption>();
            for(var candidate:plan.numbers) {
                plan.pins.put(row.id,candidate.id);
                try {
                    plan.solve(row.id);
                    options.add(candidate);
                } catch(AuthFailure unavailable) {
                    // A free room may strand another booking or a held replacement.
                }
            }
            UUID selected=choices.size()<prefix.size()?prefix.get(choices.size()):preferred;
            if(options.stream().noneMatch(o->o.id.equals(selected))) throw RoomSchedule.conflict();
            plan.pins.put(row.id,selected);
            choices.add(new RoomChoice(row.id,row.typeName,row.adults,row.children,selected,options));
        }
        if(confirmed!=null) for(var plan:plans.values()) plan.solve(null);
        return choices;
    }

    private final class Plan {
        final UUID type;
        final Set<UUID> arriving,occupied;
        final List<NumberOption> numbers;
        final List<UUID> rooms;
        final List<Stay> stays;
        final List<Interval> blocks;
        final Map<UUID,UUID> pins=new HashMap<>();

        Plan(UUID type,Set<UUID> arriving) {
            this.type=type;
            this.arriving=arriving;
            numbers=db.sql("select id,number from physical_room where type_id=? and active order by number")
                .param(type).query(NumberOption.class).list();
            rooms=numbers.stream().map(NumberOption::id).toList();
            occupied=new HashSet<>(db.sql("""
                select room_id from room_commitment join booked_stay using(booking_id)
                where type_id=? and fixed and state='CHECKED_IN'
                """).param(type).query(UUID.class).list());
            stays=db.sql("""
                select id,room_id,arrival,departure,adults,children,fixed from room_commitment
                where type_id=? and released_at is null order by fixed desc,arrival,id for update
                """).param(type).query(Stay.class).list();
            blocks=db.sql("""
                select room_id,starts,ends from room_block join physical_room r on r.id=room_id
                where type_id=? and released_at is null
                """).param(type).query(Interval.class).list();
        }

        UUID solve(UUID suggestionFor) {
            var trial=stays.stream().map(s->pins.containsKey(s.id())?
                new Stay(s.id(),pins.get(s.id()),s.arrival(),s.departure(),s.adults(),s.children(),true):s)
                .sorted(Comparator.comparingInt(s->s.fixed()?0:arriving.contains(s.id())?1:2)).toList();
            var result=RoomSchedule.allocate(rooms,blocks,trial,arriving,occupied);
            schedule.verifyReplacements(type,rooms,blocks,trial);
            for(int i=0;i<trial.size();i++) {
                var stay=trial.get(i);
                if(suggestionFor!=null) {
                    if(suggestionFor.equals(stay.id())) return result[i];
                } else if(arriving.contains(stay.id())) {
                    db.sql("""
                        update room_commitment set fixed=true,room_id=?,
                            assigned_number=(select number from physical_room where id=?) where id=?
                        """).params(result[i],result[i],stay.id()).update();
                } else if(!result[i].equals(stay.roomId())) {
                    db.sql("update room_commitment set room_id=? where id=?").params(result[i],stay.id()).update();
                }
            }
            if(suggestionFor!=null) throw RoomSchedule.conflict();
            return null;
        }
    }
}
