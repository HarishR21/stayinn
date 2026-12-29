package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import jakarta.validation.constraints.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import static com.stayinn.hotel.CatalogRules.*;

@Service
@RequiredArgsConstructor
public class AmenityService {
    private final JdbcClient db;
    private final Clock clock;
    private final CatalogAudit audit;
    private final List<AmenityUsage> usages;

    public enum Scope {
        HOTEL, ROOM_TYPE, BOTH;
        public boolean permits(Scope target) {
            return target!=null && target!=BOTH && (this==BOTH || this==target);
        }
    }

    // Hotel and room type assignments will participate under this lock in US03-03.
    public interface AmenityUsage { Set<Scope> assignedTo(UUID amenityId); }

    public record Amenity(UUID id,String name,Scope scope,long version,Instant createdAt,Instant updatedAt) {}
    public record AmenityPage(List<Amenity> items,int page,int size,String sort,long totalElements) {}
    public record NewAmenity(@NotBlank @Size(max=100) String name,@NotNull Scope scope) {
        public NewAmenity { name=normalize(name); }
    }
    public record AmenityPatch(@NotNull @PositiveOrZero Long version,@Size(min=1,max=100) String name,Scope scope) {
        public AmenityPatch { name=normalize(name); }
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public AmenityPage list(String search,String scope,String appliesTo,int page,int size,String sort) {
        String order=direction(search,page,size,sort);
        if (!Set.of("","HOTEL","ROOM_TYPE","BOTH").contains(scope)
            || !Set.of("","HOTEL","ROOM_TYPE").contains(appliesTo)) throw invalid();
        String where="""
             from amenity where strpos(lower(name),lower(:q))>0
             and (:scope='' or scope=:scope)
             and (:target='' or scope='BOTH' or scope=:target)
            """;
        var args=Map.of("q",normalize(search),"scope",scope,"target",appliesTo);
        long total=db.sql("select count(*)"+where).params(args).query(Long.class).single();
        var items=db.sql("select *"+where+" order by lower(name) "+order+",id limit :size offset :offset")
            .params(args).param("size",size).param("offset",(long)page*size).query(Amenity.class).list();
        return new AmenityPage(items,page,size,sort,total);
    }

    private static AuthFailure duplicate() { return new AuthFailure(409,"AMENITY_EXISTS"); }

    @Transactional
    public Amenity create(UUID actor,NewAmenity input) {
        Timestamp now=Timestamp.from(clock.instant());
        return audit.record(actor,"AMENITY_CREATED",db.sql("""
            insert into amenity(id,name,scope,created_at,updated_at) values (?,?,?,?,?)
            on conflict do nothing returning *
            """).params(UUID.randomUUID(),input.name(),input.scope().name(),now,now)
            .query(Amenity.class).optional().orElseThrow(AmenityService::duplicate));
    }

    @Transactional
    public Amenity edit(UUID actor,UUID id,AmenityPatch input) {
        if (input.name()==null && input.scope()==null) throw invalid();
        Amenity current=db.sql("select * from amenity where id=? for update").param(id)
            .query(Amenity.class).optional().orElseThrow(CatalogRules::missing);
        if (current.version()!=input.version()) throw stale();
        Scope next=input.scope()==null ? current.scope() : input.scope();
        for (var usage:usages) {
            if (!usage.assignedTo(id).stream().allMatch(next::permits))
                throw new AuthFailure(409,"AMENITY_IN_USE");
        }
        try {
            return audit.record(actor,"AMENITY_EDITED",db.sql("""
                update amenity set name=?,scope=?,version=version+1,updated_at=? where id=? returning *
                """).params(input.name()==null ? current.name() : input.name(),next.name(),
                    Timestamp.from(clock.instant()),id).query(Amenity.class).single());
        } catch (DuplicateKeyException conflict) { throw duplicate(); }
    }
}
