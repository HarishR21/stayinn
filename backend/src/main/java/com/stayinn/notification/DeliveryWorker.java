package com.stayinn.notification;

import com.stayinn.jobs.Work;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class DeliveryWorker {
    private final JdbcClient db;
    private final MailSender sender;
    private final Clock clock;
    private final TransactionTemplate tx;

    public DeliveryWorker(JdbcClient db,MailSender sender,Clock clock,javax.sql.DataSource source) {
        this.db=db;
        this.sender=sender;
        this.clock=clock;
        // Use JDBC savepoints so a failed inbox insert can still record its retry.
        this.tx=new TransactionTemplate(new JdbcTransactionManager(source));
    }
    private static final int[] DELAYS={60,300,900,0};

    private record Delivery(long id,UUID eventId,UUID recipient,String channel,int attempts,
                            String email,String subject,String body) {}

    public void dispatch() { dispatch(new Work()); }

    public void dispatch(Work work) {
        for (int i=0;i<100;i++) {
            if (!deliverOne(work)) break;
        }
    }

    public boolean deliverOne() { return deliverOne(new Work()); }

    private boolean deliverOne(Work work) {
        return Boolean.TRUE.equals(tx.execute(transaction -> {
            var delivery=db.sql("""
                select d.id,d.event_id,d.recipient,d.channel,d.attempts,a.email,e.subject,e.body
                from notification_delivery d join notification_event e on e.id=d.event_id
                join account a on a.id=d.recipient
                where d.status='PENDING' and d.due_at<=?
                -- Deliver the inbox batch before waiting on SMTP for the same deadline.
                order by d.due_at,(d.channel='INBOX') desc,d.id limit 1 for update of d skip locked
                """).param(Timestamp.from(clock.instant())).query(Delivery.class).optional();
            if (delivery.isEmpty()) return false;
            var item=delivery.get();
            String status="SENT";
            String error=null;
            int delay=0;
            // Inbox changes need a savepoint. SMTP failures leave the database transaction usable.
            var savepoint=item.channel().equals("INBOX") ? transaction.createSavepoint() : null;
            try {
                if (item.channel().equals("INBOX")) {
                    db.sql("""
                        insert into inbox_message(id,event_id,recipient,delivered_at)
                        values (?,?,?,?) on conflict(event_id,recipient) do nothing
                        """).params(UUID.randomUUID(),item.eventId(),item.recipient(),Timestamp.from(clock.instant())).update();
                } else {
                    var mail=new SimpleMailMessage();
                    mail.setFrom("StayInn <accounts@stayinn.local>");
                    mail.setTo(item.email());
                    mail.setSubject(item.subject());
                    mail.setText(item.body());
                    sender.send(mail);
                }
            } catch (RuntimeException failure) {
                if(savepoint!=null) transaction.rollbackToSavepoint(savepoint);
                error=failure.getClass().getSimpleName();
                delay=DELAYS[item.attempts()];
                status=delay==0 ? "FAILED" : "PENDING";
            }
            db.sql("""
                update notification_delivery set attempts=attempts+1,status=?,last_error=?,due_at=? where id=?
                """).params(status,error,Timestamp.from(clock.instant().plusSeconds(delay)),item.id()).update();
            if(error==null) work.processed(); else work.failed();
            return true;
        }));
    }
}
