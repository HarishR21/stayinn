package com.stayinn;

import java.util.*;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class NotificationChecks {
    static void assertRecipients(JdbcClient db,UUID target,String event,UUID... recipients) {
        var intended=new ArrayList<>(List.of(recipients));
        if(event.endsWith("SUBMITTED") || event.equals("REFUND_FAILED"))
            intended.addAll(db.sql("select id from account where role='ADMIN' and status='ACTIVE'").query(UUID.class).list());
        var expected=intended.stream().flatMap(id->Stream.of(id+"/EMAIL",id+"/INBOX")).sorted().toList();
        var actual=db.sql("""
            select d.recipient||'/'||d.channel from notification_delivery d join notification_event e on e.id=d.event_id
            where target_id=? and event_type=?
            """).params(target,event).query(String.class).list();
        assertEquals(expected,actual.stream().sorted().toList(),event);
    }
}
