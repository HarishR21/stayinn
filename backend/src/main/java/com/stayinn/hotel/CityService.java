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
public class CityService {
    private final JdbcClient db;
    private final Clock clock;
    private final CatalogAudit audit;
    private final List<CityUsage> usages;

    public interface CityUsage {
        boolean hasApprovedHotel(UUID cityId);
        boolean hasSuspendedHotel(UUID cityId);
    }

    public record City(UUID id,String name,String state,String country,boolean active,long version,
                       Instant createdAt,Instant updatedAt) {}
    public record CityPage(List<City> items,int page,int size,String sort,long totalElements,List<String> states) {}
    public record NewCity(@NotBlank @Size(max=100) String name,@NotBlank @Size(max=100) String state) {
        public NewCity { name=normalize(name); state=normalize(state); }
    }
    public record CityPatch(@NotNull @PositiveOrZero Long version,@Size(min=1,max=100) String name,
                            @Size(min=1,max=100) String state,Boolean active) {
        public CityPatch { name=normalize(name); state=normalize(state); }
    }
    public record CityVersion(@NotNull @PositiveOrZero Long version) {}

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public CityPage list(String search,String status,int page,int size,String sort) {
        String order=direction(search,page,size,sort);
        if (!Set.of("ACTIVE","INACTIVE","ALL").contains(status)) throw invalid();
        String where="""
             from city where (:status='ALL' or active=(:status='ACTIVE'))
             and (strpos(lower(name),lower(:q))>0 or strpos(lower(state),lower(:q))>0)
            """;
        var args=Map.of("q",normalize(search),"status",status);
        long total=db.sql("select count(*)"+where).params(args).query(Long.class).single();
        var items=db.sql("select *"+where+" order by lower(name) "+order+",lower(state),id limit :size offset :offset")
            .params(args).param("size",size).param("offset",(long)page*size).query(City.class).list();
        return new CityPage(items,page,size,sort,total,STATES);
    }

    @Transactional
    public City create(UUID actor,NewCity input) {
        Timestamp now=Timestamp.from(clock.instant());
        return audit.record(actor,"CITY_CREATED",db.sql("""
            insert into city(id,name,state,created_at,updated_at) values (?,?,?,?,?)
            on conflict do nothing returning *
            """).params(UUID.randomUUID(),input.name(),state(input.state()),now,now)
            .query(City.class).optional().orElseThrow(CityService::duplicate));
    }

    private static AuthFailure duplicate() { return new AuthFailure(409,"CITY_EXISTS"); }

    @Transactional
    public City edit(UUID actor,UUID id,CityPatch input) {
        if (Boolean.FALSE.equals(input.active()) ||
            (input.name()==null && input.state()==null && input.active()==null)) throw invalid();
        return update(actor,id,input.version(),input.name(),input.state(),input.active());
    }

    @Transactional
    public City deactivate(UUID actor,UUID id,CityVersion input) {
        return update(actor,id,input.version(),null,null,false);
    }

    private City update(UUID actor,UUID id,long version,String name,String region,Boolean active) {
        City current=db.sql("select * from city where id=? for update").param(id)
            .query(City.class).optional().orElseThrow(CatalogRules::missing);
        if (current.version()!=version || (active!=null && active==current.active())) throw stale();
        String nextState=region==null ? current.state() : state(region);
        boolean rename=(name!=null && !name.equals(current.name())) || !nextState.equals(current.state());
        checkCityChange(usages.stream().anyMatch(usage->usage.hasApprovedHotel(id)
            || (rename && usage.hasSuspendedHotel(id))));
        try {
            String action=active==null ? "CITY_EDITED" : active ? "CITY_REACTIVATED" : "CITY_DEACTIVATED";
            return audit.record(actor,action,db.sql("""
                update city set name=?,state=?,active=?,version=version+1,updated_at=? where id=? returning *
                """).params(name==null ? current.name() : name,nextState,active==null ? current.active() : active,
                    Timestamp.from(clock.instant()),id).query(City.class).single());
        } catch (DuplicateKeyException conflict) { throw duplicate(); }
    }
}
