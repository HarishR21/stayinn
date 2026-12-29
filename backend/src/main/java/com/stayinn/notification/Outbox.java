package com.stayinn.notification;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class Outbox {
    private final JdbcClient db;
    private final Clock clock;

    @Transactional(propagation=Propagation.MANDATORY)
    public void enqueue(String type,UUID target,String subject,String body,Collection<UUID> recipients) {
        UUID event=UUID.randomUUID();
        Timestamp now=Timestamp.from(clock.instant());
        db.sql("insert into notification_event(id,event_type,target_id,occurred_at,subject,body) values (?,?,?,?,?,?)")
            .params(event,type,target,now,subject,body).update();
        for (UUID recipient : new HashSet<>(recipients)) {
            db.sql("""
                insert into notification_delivery(event_id,recipient,channel,due_at)
                select ?,?,channel,? from (values ('INBOX'),('EMAIL')) as channels(channel)
                """).params(event,recipient,now).update();
        }
    }
}
