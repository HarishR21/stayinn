package com.stayinn.inventory;

import com.stayinn.auth.AuthFailure;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class RoomSchedule {
    private final JdbcClient db;
    private final Clock clock;

    record Interval(UUID roomId,LocalDate starts,LocalDate ends) {
        boolean overlaps(Stay stay) {
            return starts.isBefore(stay.departure) && ends.isAfter(stay.arrival);
        }
    }
    record Stay(UUID id,UUID roomId,LocalDate arrival,LocalDate departure,int adults,int children,boolean fixed) {}
    record Limits(boolean active,int maxOccupancy,int maxAdults,int maxChildren) {}

    static AuthFailure conflict() { return new AuthFailure(409,"ROOM_COMMITTED"); }

    // Caller holds both type locks. Do not allow a transfer to silently move a maintenance block.
    void movable(UUID room,LocalDate today) {
        if (db.sql("""
            select exists(select from room_block where room_id=? and released_at is null and ends>?)
                or exists(select from room_commitment where room_id=? and fixed and released_at is null
                    and (retained_until is null or retained_until>?))
            """).params(room,today,room,Timestamp.from(clock.instant())).query(Boolean.class).single()) throw conflict();
    }

    void expire(UUID type) {
        var now=Timestamp.from(clock.instant());
        db.sql("""
            update room_commitment set released_at=retained_until
            where type_id=? and released_at is null and retained_until<=?
            """).params(type,now).update();
        var expired=db.sql("""
            update room_commitment set released_at=? where type_id=? and released_at is null and hold_until<=?
            returning room_id,arrival as starts,departure as ends
            """).params(now,type,now).query(Interval.class).list();
        for (var span:expired)
            db.sql("update nightly_inventory set held=held-1 where type_id=? and stay_date>=? and stay_date<?")
                .params(type,span.starts,span.ends).update();
    }

    void verify(UUID type,LocalDate today,int count) {
        expire(type);
        // Reject an overfull night before attempting any combinatorial placement search.
        if (db.sql("""
            select exists(select from nightly_inventory where type_id=? and stay_date>=?
                and blocked+held+sold>?)
            """).params(type,today,count).query(Boolean.class).single()) throw conflict();
        place(type,today);
    }

    // The proposed block is already visible inside the caller's transaction.
    void checkBlock(UUID type,UUID room,LocalDate today,LocalDate start,LocalDate end) {
        var dates=db.sql("""
            select stay_date from nightly_inventory n
            where type_id=? and stay_date>=? and stay_date<? and (
                blocked+held+sold>=total or exists (
                    select from room_commitment c where c.room_id=? and c.fixed and c.released_at is null
                    and c.arrival<=n.stay_date and c.departure>n.stay_date))
            order by stay_date
            """).params(type,start,end,room).query(LocalDate.class).list();
        if (dates.isEmpty()) {
            try {
                place(type,today);
                return;
            } catch (AuthFailure impossible) {
                dates=db.sql("""
                    select distinct stay_date from nightly_inventory n join room_commitment c on c.type_id=n.type_id
                    where n.type_id=? and c.released_at is null and c.arrival<=stay_date and c.departure>stay_date
                    and stay_date>=? and stay_date<? order by stay_date
                    """).params(type,start,end).query(LocalDate.class).list();
            }
        }
        if (dates.isEmpty()) dates=start.datesUntil(end).toList();
        var references=db.sql("""
            select distinct booking_reference from room_commitment c join nightly_inventory n on n.type_id=c.type_id
            where c.type_id=:type and c.released_at is null and booking_reference is not null
              and n.stay_date in (:dates) and c.arrival<=n.stay_date and c.departure>n.stay_date
            order by booking_reference
            """).param("type",type).param("dates",dates).query(String.class).list();
        throw new MaintenanceConflict("MAINTENANCE_CONFLICT",dates,references);
    }

    private void place(UUID type,LocalDate today) {
        var stays=db.sql("""
            select id,room_id,arrival,departure,adults,children,fixed from room_commitment
            where type_id=? and released_at is null order by fixed desc,arrival,id for update
            """).param(type).query(Stay.class).list();
        var limits=db.sql("select active,max_occupancy,max_adults,max_children from room_type where id=?")
            .param(type).query(Limits.class).single();
        if (!limits.active && db.sql("""
            select exists(select from nightly_inventory where type_id=? and stay_date>=? and held+sold>0)
            """).params(type,today).query(Boolean.class).single()) throw conflict();
        if (stays.isEmpty()) return;
        for (Stay stay:stays)
            if (!limits.active || stay.adults>limits.maxAdults || stay.children>limits.maxChildren
                || (long)stay.adults+stay.children>limits.maxOccupancy) throw conflict();
        var rooms=db.sql("select id from physical_room where type_id=? and active order by id")
            .param(type).query(UUID.class).list();
        var blocks=db.sql("""
            select room_id,starts,ends from room_block join physical_room r on r.id=room_id
            where type_id=? and released_at is null
            """).param(type).query(Interval.class).list();
        var assigned=allocate(rooms,blocks,stays);
        verifyReplacements(type,rooms,blocks,stays);
        for (int i=0;i<stays.size();i++)
            if (!assigned[i].equals(stays.get(i).roomId))
                db.sql("update room_commitment set room_id=? where id=?")
                    .params(assigned[i],stays.get(i).id).update();
    }

    record Replacement(UUID typeId,UUID move,UUID commitment,boolean extra,LocalDate arrival,LocalDate departure) {}

    Map<UUID,List<Replacement>> replacements(Collection<UUID> types,Instant now) {
        // Disjoint moves already hold their entire new stay as one continuous interval.
        return db.sql("""
            select c.type_id,m.id as move,c.id as commitment,c.move_id is not null as extra,m.arrival,m.departure
            from room_commitment c join stay_move m on m.booking_id=c.booking_id
            join booked_stay b on b.booking_id=c.booking_id
            where c.type_id in (:types) and c.released_at is null and m.status='HELD' and m.expires_at>:now
              and b.arrival<m.departure and b.departure>m.arrival
            """).param("types",types).param("now",Timestamp.from(now)).query(Replacement.class).list().stream()
            .collect(java.util.stream.Collectors.groupingBy(Replacement::typeId));
    }

    void verifyReplacements(UUID type,List<UUID> rooms,List<Interval> blocks,List<Stay> stays) {
        verifyPlans(rooms,blocks,stays,replacements(List.of(type),clock.instant()).get(type));
    }

    static void verifyPlans(List<UUID> rooms,List<Interval> blocks,List<Stay> stays,List<Replacement> alternatives) {
        if(alternatives==null || alternatives.isEmpty()) return;
        // With interchangeable rooms, moving only reduces the already feasible nightly demand.
        if(blocks.isEmpty() && stays.stream().noneMatch(Stay::fixed)) return;
        var plans=new HashMap<UUID,Map<UUID,Replacement>>();
        for(var row:alternatives)
            plans.computeIfAbsent(row.move,k->new HashMap<>()).put(row.commitment,row);
        // A continuous placement covering both dates of each move proves every outcome at once.
        // If that stronger condition fails, allow different placements for different outcomes.
        if(plans.size()>1) {
            var targets=new HashMap<UUID,Replacement>();
            plans.values().forEach(targets::putAll);
            var combined=new ArrayList<Stay>();
            for(var stay:stays) {
                var target=targets.get(stay.id);
                if(target==null) combined.add(stay);
                else if(!target.extra) combined.add(new Stay(stay.id,stay.roomId,
                    stay.arrival.isBefore(target.arrival)?stay.arrival:target.arrival,
                    stay.departure.isAfter(target.departure)?stay.departure:target.departure,
                    stay.adults,stay.children,false));
            }
            try {
                allocate(rooms,blocks,combined);
                return;
            } catch(AuthFailure conflict) {
                // Original and incremental nights may legitimately occupy different rooms.
            }
        }
        verifyCaptures(rooms,blocks,stays,new ArrayList<>(plans.values()),0);
    }

    // Any subset can capture while the others still hold their original and extra nights.
    private static void verifyCaptures(List<UUID> rooms,List<Interval> blocks,List<Stay> stays,
                                       List<Map<UUID,Replacement>> plans,int start) {
        for(int i=start;i<plans.size();i++) {
            var plan=plans.get(i);
            var proposed=new ArrayList<Stay>();
            for(var stay:stays) {
                var target=plan.get(stay.id);
                if(target==null) proposed.add(stay);
                else if(!target.extra) proposed.add(new Stay(stay.id,stay.roomId,target.arrival,target.departure,
                    stay.adults,stay.children,false));
            }
            allocate(rooms,blocks,proposed);
            verifyCaptures(rooms,blocks,proposed,plans,i+1);
        }
    }

    // Iterative backtracking. Try existing placements first, then reconsider provisional choices.
    static UUID[] allocate(List<UUID> rooms,List<Interval> blocks,List<Stay> stays) {
        return allocate(rooms,blocks,stays,Set.of(),Set.of());
    }

    static UUID[] allocate(List<UUID> rooms,List<Interval> blocks,List<Stay> stays,
                           Set<UUID> arriving,Set<UUID> occupied) {
        var options=new ArrayList<List<UUID>>();
        for (Stay stay:stays) {
            var available=new ArrayList<UUID>();
            for (UUID room:rooms) {
                // Search probes have no persisted commitment identity.
                if (stay.id!=null && arriving.contains(stay.id) && occupied.contains(room)) continue;
                if (stay.fixed && !room.equals(stay.roomId)) continue;
                if (blocks.stream().anyMatch(b->b.roomId.equals(room) && b.overlaps(stay))) continue;
                if (room.equals(stay.roomId)) available.addFirst(room);
                else available.add(room);
            }
            if (available.isEmpty()) throw conflict();
            options.add(available);
        }
        var placed=new UUID[stays.size()];
        var next=new int[stays.size()];
        int i=0;
        while (i<stays.size()) {
            if (next[i]==options.get(i).size()) {
                next[i]=0;
                if (--i<0) throw conflict();
                continue;
            }
            UUID candidate=options.get(i).get(next[i]++);
            boolean free=true;
            for (int j=0;j<i;j++) {
                Stay prior=stays.get(j);
                if (candidate.equals(placed[j]) && new Interval(candidate,prior.arrival,prior.departure).overlaps(stays.get(i))) {
                    free=false;
                    break;
                }
            }
            if (free) placed[i++]=candidate;
        }
        return placed;
    }
}
