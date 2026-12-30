package com.stayinn.reporting;

import com.stayinn.auth.AuthFailure;
import java.sql.Timestamp;
import java.time.*;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

record ReportScope(LocalDate start,LocalDate end,UUID cityId,UUID hotelId,Instant now) {
    ReportScope {
        if (start==null || end==null || !end.isAfter(start) || start.getYear()<1 || end.getYear()>9999)
            throw new AuthFailure(400,"VALIDATION_FAILED");
    }

    // Reuse the scope without filtering out suspended hotels or inactive destinations.
    JdbcClient.StatementSpec query(JdbcClient db,String sql) {
        var statement=db.sql("""
            with scope as (
                select h.id,h.name,h.city_id,c.name city,c.state
                from hotel h join city c on c.id=h.city_id
                where (cast(:city as uuid) is null or c.id=:city)
                  and (cast(:hotel as uuid) is null or h.id=:hotel)
            )
            """+sql).param("city",cityId).param("hotel",hotelId).param("start",start).param("end",end);
        if(sql.contains(":instant")) statement.param("instant",Timestamp.from(now));
        return statement;
    }

    // At 11:00 exactly, departure still releases tonight. Match DepartureAmounts.end.
    static final String NIGHTS="""
        , nights as (
            select n.*, n.checked_in_at is not null and n.stay_date >= (n.checked_in_at at time zone n.zone)::date
                and n.stay_date < coalesce(n.used_until,
                    local_time::date + (local_time::time > time '11:00')::int) as occupied
            from report_night n join scope h on h.id=n.hotel_id
            cross join lateral (select cast(:instant as timestamptz) at time zone n.zone local_time) t
        )
        """;
}
