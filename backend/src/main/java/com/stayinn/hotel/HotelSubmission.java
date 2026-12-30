package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import jakarta.validation.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class HotelSubmission {
    private final JdbcClient db;
    private final Clock clock;
    private final com.stayinn.inventory.NightlyStock stock;
    private final TransactionTemplate tx;
    private final PropertyImages images;
    private final HotelCatalog catalog;
    private final ObjectMapper json;
    private final ApplicationEventPublisher events;

    public record Submission(@NotNull UUID requestId,@PositiveOrZero Long version,@NotNull @Valid Listing listing) {}
    public record Receipt(UUID hotelId) {}
    record Change(UUID hotel,UUID actor,String from,String action,String reason) {}

    static AuthFailure stale() { return new AuthFailure(409,"HOTEL_STATE"); }

    void lockPartner(UUID owner) {
        if (db.sql("""
            select a.id from account a join partner_profile p on p.account_id=a.id
            where a.id=? and a.status='ACTIVE' and a.role='PARTNER' and p.review_status='APPROVED'
            for update of a
            """).param(owner).query(UUID.class).optional().isEmpty())
            throw new AuthFailure(409,"OWNER_INACTIVE");
    }

    public Receipt submit(UUID owner,UUID existing,Submission input,List<MultipartFile> files) {
        if ((existing==null)!=(input.version()==null)) throw CatalogRules.invalid();
        input.listing().check();
        if (existing!=null && !db.sql("select exists(select 1 from hotel where id=? and owner_id=?)")
            .params(existing,owner).query(Boolean.class).single()) throw CatalogRules.missing();
        var staged=images.stage(files);
        return tx.execute(transaction->{
            lockPartner(owner);
            UUID id=existing==null ? UUID.randomUUID() : existing;
            if (existing!=null) {
                var revision=db.sql("""
                    select version from hotel where id=? and owner_id=? and status='REJECTED' for update
                    """).params(id,owner).query(Long.class).optional().orElseThrow(HotelSubmission::stale);
                if (!revision.equals(input.version())) throw stale();
            }
            catalog.lockAndValidate(input.listing());
            var selected=new HashMap<UUID,PropertyImages.Photo>();
            var listing=images.resolve(input.listing(),staged,images.retained(id),selected);
            var now=Timestamp.from(clock.instant());
            String snapshot=json.writeValueAsString(listing);
            if (existing==null) {
                int inserted=db.sql("""
                    insert into hotel(id,owner_id,create_key,city_id,name,zone,profile,status,submitted_at)
                    values (?,?,?,?,?,?,cast(? as jsonb),'PENDING_APPROVAL',?) on conflict do nothing
                    """).params(id,owner,input.requestId(),listing.cityId(),listing.name(),listing.zone(),snapshot,now).update();
                if (inserted!=1) throw new AuthFailure(409,"HOTEL_DUPLICATE");
            } else {
                db.sql("""
                    update hotel set city_id=?,name=?,zone=?,profile=cast(? as jsonb),version=version+1,
                        status='PENDING_APPROVAL',submitted_at=? where id=?
                    """).params(listing.cityId(),listing.name(),listing.zone(),snapshot,now,id).update();
                db.sql("delete from property_image where hotel_id=?").param(id).update();
                db.sql("delete from hotel_amenity where hotel_id=?").param(id).update();
                // Rejected submissions have never been bookable. The previous revision remains in history.
                db.sql("delete from room_type where hotel_id=?").param(id).update();
            }
            images.attach(id,null,listing.images(),selected);
            for (UUID amenity:listing.amenities())
                db.sql("insert into hotel_amenity values (?,?)").params(id,amenity).update();
            for (var type:listing.types()) {
                UUID typeId=UUID.randomUUID();
                db.sql("""
                    insert into room_type(id,hotel_id,name,description,base_price,max_occupancy,max_adults,max_children)
                    values (?,?,?,?,?,?,?,?)
                    """).params(typeId,id,type.name(),type.description(),new BigDecimal(type.price()),
                        type.occupancy(),type.adults(),type.children()).update();
                images.attach(id,typeId,type.images(),selected);
                for (UUID amenity:type.amenities())
                    db.sql("insert into room_type_amenity values (?,?)").params(typeId,amenity).update();
                for (var room:type.rooms())
                    db.sql("insert into physical_room(id,hotel_id,type_id,number,floor) values (?,?,?,?,?)")
                        .params(UUID.randomUUID(),id,typeId,room.number(),room.floor()).update();
            }
            stock.ensureHorizon(id,listing.zone());
            events.publishEvent(new Change(id,owner,existing==null ? null : "REJECTED",
                existing==null ? "HOTEL_SUBMITTED" : "HOTEL_RESUBMITTED",null));
            return new Receipt(id);
        });
    }
}
