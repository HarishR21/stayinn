package com.stayinn.notification;

import com.stayinn.auth.AuthFailure;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class Inbox {
    private final JdbcClient db;
    private final Clock clock;

    public record Notice(UUID id,String subject,String body,Instant deliveredAt,Instant readAt,String destination) {}
    public record InboxPage(List<Notice> items,int page,int size,String sort,long totalElements,long unreadCount) {}
    public record ReadResult(long unreadCount) {}

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public InboxPage list(UUID user,String role,int page,int size,String sort) {
        if(page<0 || !Set.of(10,25,50).contains(size) || !"deliveredAt,desc".equals(sort))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        var items=db.sql("""
            select m.id,e.subject,e.body,m.delivered_at,m.read_at,
              case
                when :role='GUEST' and b.guest_id=:user then '/my-trips/'||b.id
                when :role='PARTNER' and h.owner_id=:user and b.id is not null
                  and h.status in ('APPROVED','SUSPENDED') then '/partner/hotels/'||h.id||'/front-desk'
                when :role='PARTNER' and h.owner_id=:user then '/partner/hotels/'||h.id
                when :role='PARTNER' and e.event_type like 'PARTNER%' then '/partner/hotels'
                when :role='ADMIN' and h.id is not null then '/admin/hotel-submissions/'||h.id
                when :role='ADMIN' and e.event_type like 'PARTNER%' then '/admin/partner-applications'
              end destination
            from inbox_message m join notification_event e on e.id=m.event_id
            left join booking b on b.id=e.target_id and split_part(e.event_type,'_',1) in ('BOOKING','PAYMENT','REFUND')
            left join booked_stay s on s.booking_id=b.id
            left join hotel h on h.id=case when split_part(e.event_type,'_',1) in ('HOTEL','COMMISSION')
                then e.target_id else s.hotel_id end
            where m.recipient=:user order by m.delivered_at desc,m.id desc limit :size offset :offset
            """).param("user",user).param("role",role).param("size",size).param("offset",(long)page*size)
            .query(Notice.class).list();
        return db.sql("""
            select count(*),count(*) filter(where read_at is null) from inbox_message where recipient=?
            """).param(user).query((rs,i)->new InboxPage(items,page,size,sort,rs.getLong(1),rs.getLong(2))).single();
    }

    @Transactional
    public ReadResult mark(UUID user,UUID id) {
        int updated=db.sql("""
            update inbox_message set read_at=? where recipient=? and read_at is null
              and (cast(? as uuid) is null or id=?)
            """).params(Timestamp.from(clock.instant()),user,id,id).update();
        if(id!=null && updated==0 && !db.sql("select exists(select from inbox_message where id=? and recipient=?)")
            .params(id,user).query(Boolean.class).single()) throw new AuthFailure(404,"RESOURCE_NOT_FOUND");
        return new ReadResult(db.sql("select count(*) from inbox_message where recipient=? and read_at is null")
            .param(user).query(Long.class).single());
    }
}
