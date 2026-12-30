package com.stayinn.hotel;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.inventory.NightlyStock;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class HotelControls {
    private final JdbcClient db;
    private final HotelSubmission submissions;
    private final HotelReview review;
    private final HotelCatalog catalog;
    private final PropertyImages photos;
    private final TransactionTemplate tx;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private final NightlyStock stock;

    public record HotelPatch(@NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max=3000) String description,
        @NotNull List<@NotNull UUID> amenities,
        @NotEmpty @Size(max=10) List<@NotBlank String> images) {
        @JsonAnySetter
        public void rejectUnknown(String name,Object value) { throw new IllegalArgumentException("Restricted field"); }
    }

    private record State(String status,long version) {}

    private UUID owner(UUID id) {
        return db.sql("select owner_id from hotel where id=?").param(id)
            .query(UUID.class).optional().orElseThrow(CatalogRules::missing);
    }

    private String lock(UUID id,long version,String... allowed) {
        var row=db.sql("select status,version from hotel where id=? for update").param(id).query(State.class).single();
        if (row.version()!=version || !List.of(allowed).contains(row.status())) throw HotelSubmission.stale();
        return row.status();
    }

    public void edit(UUID actor,UUID id,HotelPatch patch,List<MultipartFile> files) {
        if (!actor.equals(owner(id))) throw CatalogRules.missing();
        if (files.size()>patch.images().size()) throw CatalogRules.invalid();
        var staged=photos.stage(files);
        tx.executeWithoutResult(transaction->{
            submissions.lockPartner(actor);
            String status=lock(id,patch.version(),"APPROVED","SUSPENDED");
            var old=review.profile(id);
            var updated=new Listing(old.name(),patch.description().strip(),old.cityId(),old.address(),old.pin(),
                old.phone(),old.email(),old.zone(),old.latitude(),old.longitude(),patch.amenities(),patch.images(),old.types());
            updated.check();
            catalog.lockAmenities(updated);
            // Room image references remain in the snapshot and cannot be claimed a second time.
            var selected=new HashMap<UUID,PropertyImages.Photo>();
            var listing=photos.resolve(updated,staged,photos.retained(id),selected);
            db.sql("delete from property_image where hotel_id=? and type_id is null").param(id).update();
            photos.attach(id,null,listing.images(),selected);
            db.sql("delete from hotel_amenity where hotel_id=?").param(id).update();
            for (UUID amenity:listing.amenities())
                db.sql("insert into hotel_amenity values (?,?)").params(id,amenity).update();
            db.sql("update hotel set version=version+1,profile=cast(? as jsonb) where id=?")
                .params(json.writeValueAsString(listing),id).update();
            events.publishEvent(new HotelSubmission.Change(id,actor,status,"HOTEL_EDITED",null));
        });
    }

    public record Suspension(@NotNull @PositiveOrZero Long version,@NotBlank @Size(min=5,max=500) String reason) {
        public Suspension { if (reason!=null) reason=reason.strip(); }
        @JsonAnySetter public void rejectUnknown(String key,Object value) { throw new IllegalArgumentException(); }
    }

    @Transactional
    public void suspend(UUID actor,UUID id,Suspension decision) {
        submissions.lockPartner(owner(id));
        lock(id,decision.version(),"APPROVED");
        transition(actor,id,"APPROVED","SUSPENDED",decision.reason());
    }

    private void transition(UUID actor,UUID id,String from,String to,String reason) {
        db.sql("update hotel set status=?,version=version+1 where id=?").params(to,id).update();
        String action=to.equals("SUSPENDED") ? "HOTEL_SUSPENDED" : "HOTEL_REACTIVATED";
        events.publishEvent(new HotelSubmission.Change(id,actor,from,action,reason));
    }

    public record Reactivation(@NotNull @PositiveOrZero Long version,@Size(max=500) String remarks) {
        public Reactivation { remarks=remarks==null || remarks.isBlank() ? null : remarks.strip(); }
        @JsonAnySetter public void rejectUnknown(String key,Object value) { throw new IllegalArgumentException(); }
    }

    @Transactional
    public void reactivate(UUID actor,UUID id,Reactivation decision) {
        submissions.lockPartner(owner(id));
        lock(id,decision.version(),"SUSPENDED");
        var listing=review.profile(id);
        listing.check();
        catalog.lockAndValidate(listing);
        stock.ensureHorizon(id,listing.zone());
        transition(actor,id,"SUSPENDED","APPROVED",decision.remarks());
    }

    @org.springframework.context.event.EventListener
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void suspendOwned(com.stayinn.auth.AccountService.Deactivating change) {
        // AccountService already holds the owner lock. A failure rolls back the entire change.
        var hotels=db.sql("select id from hotel where owner_id=? and status='APPROVED' order by id for update")
            .param(change.account()).query(UUID.class).list();
        for (var id:hotels)
            transition(change.actor(),id,"APPROVED","SUSPENDED","Partner account deactivated");
    }
}
