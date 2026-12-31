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

    public record Notice(UUID id,String subject,String body,Instant deliveredAt,Instant readAt,String destination,String hotelName) {}
    public record InboxPage(List<Notice> items,int page,int size,String sort,long totalElements,long unreadCount) {}
    public record ReadResult(long unreadCount) {}

    private static final String SOURCE="""
             from inbox_message m join notification_event e on e.id=m.event_id
             left join booking b on b.id=e.target_id and split_part(e.event_type,'_',1) in ('BOOKING','PAYMENT','REFUND')
             left join booked_stay s on s.booking_id=b.id
             left join hotel h on h.id=case when split_part(e.event_type,'_',1) in ('HOTEL','COMMISSION')
                 then e.target_id else s.hotel_id end
             where m.recipient=:user
            """;

    private static final String HOTEL=" and h.id=:hotel and h.owner_id=:user ";

    private void authorize(UUID user,String role,UUID hotel) {
        if (hotel==null) return;
        if (!"PARTNER".equals(role)) throw new AuthFailure(403,"ACCESS_DENIED");
        if (!db.sql("select exists(select from hotel where id=? and owner_id=?)")
            .params(hotel,user).query(Boolean.class).single()) throw new AuthFailure(404,"RESOURCE_NOT_FOUND");
    }

    private JdbcClient.StatementSpec scoped(String sql,UUID user,UUID hotel) {
        var query=db.sql(sql).param("user",user);
        return hotel==null ? query : query.param("hotel",hotel);
    }

    private String counts(UUID hotel) {
        return "select count(*),count(*) filter(where m.read_at is null) "+
            (hotel==null ? "from inbox_message m where m.recipient=:user" : SOURCE+HOTEL);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public InboxPage list(UUID user,String role,int page,int size,String sort,UUID hotel) {
        if(page<0 || !Set.of(10,25,50).contains(size) || !"deliveredAt,desc".equals(sort))
            throw new AuthFailure(400,"VALIDATION_FAILED");
        authorize(user,role,hotel);
        var items=scoped("""
            select m.id,e.subject,e.body,m.delivered_at,m.read_at,
              case
                when :role='GUEST' and b.guest_id=:user then '/my-trips/'||b.id
                when :role='PARTNER' and h.owner_id=:user and b.id is not null
                  and h.status in ('APPROVED','SUSPENDED') then '/partner/hotels/'||h.id||'/front-desk'
                when :role='PARTNER' and h.owner_id=:user then '/partner/hotels/'||h.id
                when :role='PARTNER' and e.event_type like 'PARTNER%' then '/partner/hotels'
                when :role='ADMIN' and h.id is not null then '/admin/hotel-submissions/'||h.id
                when :role='ADMIN' and e.event_type like 'PARTNER%' then '/admin/partner-applications'
              end destination,
              case when :role='PARTNER' and h.owner_id=:user then h.name end hotel_name
            """+SOURCE+(hotel==null?"":HOTEL)+" order by m.delivered_at desc,m.id desc limit :size offset :offset",user,hotel)
            .param("role",role).param("size",size).param("offset",(long)page*size).query(Notice.class).list();
        return scoped(counts(hotel),user,hotel)
            .query((rs,i)->new InboxPage(items,page,size,sort,rs.getLong(1),rs.getLong(2))).single();
    }

    @Transactional
    public ReadResult mark(UUID user,String role,UUID id,UUID hotel) {
        authorize(user,role,hotel);
        String eligible=hotel==null ? "recipient=:user" : "id in (select m.id "+SOURCE+HOTEL+")";
        if (id!=null) {
            eligible+=" and id=:message";
            if (!scoped("select exists(select from inbox_message where "+eligible+")",user,hotel)
                .param("message",id).query(Boolean.class).single()) throw new AuthFailure(404,"RESOURCE_NOT_FOUND");
        }
        var update=scoped("update inbox_message set read_at=:now where read_at is null and "+eligible,user,hotel)
            .param("now",Timestamp.from(clock.instant()));
        if (id!=null) update.param("message",id);
        update.update();
        return scoped(counts(hotel),user,hotel).query((rs,i)->new ReadResult(rs.getLong(2))).single();
    }
}
