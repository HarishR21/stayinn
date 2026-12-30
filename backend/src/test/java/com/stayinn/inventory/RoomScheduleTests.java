package com.stayinn.inventory;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.RoomSchedule.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RoomScheduleTests {
    final UUID a=UUID.randomUUID(),b=UUID.randomUUID();
    final LocalDate day=LocalDate.of(2026,12,30);
    Stay stay(UUID room,int start,int end,boolean fixed) {
        return new Stay(UUID.randomUUID(),room,day.plusDays(start),day.plusDays(end),1,0,fixed);
    }

    @Test void alternatingRoomsDoNotGuaranteeContinuity() {
        var blocks=List.of(new Interval(a,day,day.plusDays(1)),new Interval(b,day.plusDays(1),day.plusDays(2)));
        assertThrows(AuthFailure.class,()->RoomSchedule.allocate(List.of(a,b),blocks,List.of(stay(a,0,2,false))));
        assertArrayEquals(new UUID[]{b,a},RoomSchedule.allocate(List.of(a,b),blocks,List.of(stay(a,0,1,false),stay(b,1,2,false))));
    }

    @Test void reconsiderGreedyPlacementAndRespectFixedRooms() {
        var blocks=List.of(new Interval(b,day.plusDays(2),day.plusDays(3)));
        var later=stay(a,1,3,false);
        assertArrayEquals(new UUID[]{b,a},RoomSchedule.allocate(List.of(a,b),blocks,List.of(stay(a,0,2,false),later)));
        assertThrows(AuthFailure.class,()->RoomSchedule.allocate(List.of(a,b),blocks,List.of(stay(a,0,2,true),later)));
        assertArrayEquals(new UUID[]{a,a},RoomSchedule.allocate(List.of(a),List.of(),List.of(stay(a,0,1,true),later)));
    }
}
