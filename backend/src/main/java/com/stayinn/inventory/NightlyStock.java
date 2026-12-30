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

    public void ensureHorizon(UUID hotel,String zone) {
        LocalDate today=LocalDate.now(clock.withZone(ZoneId.of(zone)));
        db.sql("""
            insert into nightly_inventory(type_id,stay_date,total)
            select totals.type_id,cast(? as date)+offsets.n,totals.rooms
            from (select type_id,count(*) as rooms from physical_room
                  where hotel_id=? and active group by type_id) totals
            cross join generate_series(0,179) offsets(n)
            on conflict (type_id,stay_date) do nothing
            """).params(today,hotel).update();
    }
}
