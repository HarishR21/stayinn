package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.NightlyStock;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class HotelReview {
    private final JdbcClient db;
    private final ObjectMapper json;
    private final HotelSubmission submissions;
    private final NightlyStock stock;
    private final HotelCatalog catalog;
    private final ApplicationEventPublisher events;

    public record Decision(@NotNull @PositiveOrZero Long version) {}
    public record Refusal(@NotNull @PositiveOrZero Long version,@NotBlank @Size(min=5,max=500) String reason) {
        public Refusal { if (reason!=null) reason=reason.strip(); }
    }
    public record HotelRow(UUID id,String name,String city,String state,String businessName,String status,
                           long version,Instant submittedAt,String cover,int typeCount,int roomCount,
                           String reason,Instant decidedAt) {}
    public record Portfolio(List<HotelRow> items,int page,int size,String sort,long totalElements) {}
    public record Milestone(String action,Instant occurredAt,String reason,long version) {}
    public record HotelDetail(HotelRow hotel,Listing listing,Map<String,String> amenityNames,List<Milestone> history) {}

    private static final String FIELDS="""
        select h.id,h.name,c.name as city,c.state,p.business_name,h.status,h.version,h.submitted_at,
          h.profile->'images'->>0 as cover,
          (select count(*) from room_type where hotel_id=h.id and active) as type_count,
          (select count(*) from physical_room where hotel_id=h.id and active) as room_count,
          last.reason,case when h.status<>'PENDING_APPROVAL' then last.occurred_at end as decided_at
        """;
    private static final String SOURCE="""
         from hotel h join partner_profile p on p.account_id=h.owner_id join city c on c.id=h.city_id
         left join lateral (
           select reason,occurred_at from hotel_history where hotel_id=h.id and action not in ('HOTEL_EDITED','INVENTORY_EDITED')
           order by version desc limit 1
         ) last on true
         where (:admin or h.owner_id=:actor)
        """;

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Portfolio list(UUID actor,boolean admin,String search,String status,int page,int size) {
        if (!Set.of("","PENDING_APPROVAL","REJECTED","APPROVED","SUSPENDED").contains(status)
            || page<0 || !Set.of(10,25,50).contains(size) || search.length()>150) throw CatalogRules.invalid();
        var args=Map.of("actor",actor,"admin",admin,"search",search.strip(),"status",status);
        String where=SOURCE+"""
             and (:status='' or h.status=:status)
             and (strpos(lower(h.name),lower(:search))>0 or strpos(lower(c.name),lower(:search))>0
               or strpos(lower(p.business_name),lower(:search))>0)
            """;
        long total=db.sql("select count(*)"+where).params(args).query(Long.class).single();
        var items=db.sql(FIELDS+where+" order by h.submitted_at desc,h.id limit :limit offset :offset")
            .params(args).param("limit",size).param("offset",(long)page*size).query(HotelRow.class).list();
        return new Portfolio(items,page,size,"submittedAt,desc",total);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public HotelDetail detail(UUID actor,boolean admin,UUID id) {
        var row=db.sql(FIELDS+SOURCE+" and h.id=:id").param("actor",actor).param("admin",admin).param("id",id)
            .query(HotelRow.class).optional().orElseThrow(CatalogRules::missing);
        var listing=profile(id);
        Map<String,String> names=new HashMap<>();
        db.sql("""
            select id,name from amenity where id in (
             select amenity_id from hotel_amenity where hotel_id=?
             union select amenity_id from room_type_amenity join room_type on type_id=id where hotel_id=?)
            """).params(id,id).query(rs->{ while(rs.next()) names.put(rs.getString(1),rs.getString(2)); return true; });
        var history=db.sql("select action,occurred_at,reason,version from hotel_history where hotel_id=? order by version desc")
            .param(id).query(Milestone.class).list();
        return new HotelDetail(row,listing,names,history);
    }

    Listing profile(UUID id) {
        return json.readValue(db.sql("select profile::text from hotel where id=?").param(id).query(String.class).single(),Listing.class);
    }

    @Transactional
    public void decide(UUID actor,UUID id,long version,String reason) {
        var owner=db.sql("select owner_id from hotel where id=?").param(id).query(UUID.class)
            .optional().orElseThrow(CatalogRules::missing);
        // Both decisions acquire the owner before the hotel. Notification recipients
        // also reference the owner, even when rejection is the winning decision.
        if (reason==null) submissions.lockPartner(owner);
        else db.sql("select id from account where id=? for key share").param(owner).query(UUID.class).single();
        long current=db.sql("select version from hotel where id=? and status='PENDING_APPROVAL' for update")
            .param(id).query(Long.class).optional().orElseThrow(HotelSubmission::stale);
        if (current!=version) throw HotelSubmission.stale();
        if (reason==null) {
            Listing listing=profile(id);
            catalog.lockAndValidate(listing);
            stock.ensureHorizon(id,listing.zone());
        } else if (reason.isBlank() || reason.length()<5 || reason.length()>500) throw CatalogRules.invalid();
        String next=reason==null ? "APPROVED" : "REJECTED";
        db.sql("update hotel set status=?,version=version+1 where id=?").params(next,id).update();
        events.publishEvent(new HotelSubmission.Change(id,actor,"PENDING_APPROVAL","HOTEL_"+next,reason));
    }
}
