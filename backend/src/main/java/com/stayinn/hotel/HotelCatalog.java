package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import com.stayinn.hotel.AmenityService.Scope;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class HotelCatalog {
    private final JdbcClient db;

    @Bean
    CityService.CityUsage cityUsage() {
        return new CityService.CityUsage() {
            public boolean hasApprovedHotel(UUID id) { return used(id,"APPROVED"); }
            public boolean hasSuspendedHotel(UUID id) { return used(id,"SUSPENDED"); }
            private boolean used(UUID id,String status) {
                return db.sql("select exists(select 1 from hotel where city_id=? and status=?)")
                    .params(id,status).query(Boolean.class).single();
            }
        };
    }

    @Bean
    AmenityService.AmenityUsage amenityUsage() {
        return id->{
            var scopes=EnumSet.noneOf(Scope.class);
            if (db.sql("select exists(select 1 from hotel_amenity where amenity_id=?)")
                .param(id).query(Boolean.class).single()) scopes.add(Scope.HOTEL);
            if (db.sql("select exists(select 1 from room_type_amenity where amenity_id=?)")
                .param(id).query(Boolean.class).single()) scopes.add(Scope.ROOM_TYPE);
            return scopes;
        };
    }

    void lockAndValidate(Listing listing) {
        if (db.sql("select id from city where id=? and active for share").param(listing.cityId())
            .query(UUID.class).optional().isEmpty()) throw new AuthFailure(409,"CITY_INACTIVE");
        lockAmenities(listing);
    }

    void lockAmenities(Listing listing) {
        var ids=new HashSet<>(listing.amenities());
        for (var type:listing.types()) ids.addAll(type.amenities());
        if (ids.isEmpty()) return;
        Map<UUID,Scope> allowed=new HashMap<>();
        db.sql("select id,scope from amenity where id in (:ids) order by id for share").param("ids",ids)
            .query(rs->{
                while (rs.next()) allowed.put(rs.getObject(1,UUID.class),Scope.valueOf(rs.getString(2)));
                return true;
            });
        if (allowed.size()!=ids.size() || listing.amenities().stream().anyMatch(id->!allowed.get(id).permits(Scope.HOTEL))
            || listing.types().stream().flatMap(type->type.amenities().stream())
                .anyMatch(id->!allowed.get(id).permits(Scope.ROOM_TYPE)))
            throw new AuthFailure(409,"AMENITY_SCOPE");
    }

    void updateTypeAmenities(UUID type,List<UUID> ids) {
        if (new HashSet<>(ids).size()!=ids.size()) throw CatalogRules.invalid();
        if (!ids.isEmpty() && db.sql("""
            select id from amenity where id in (:ids) and scope in ('BOTH','ROOM_TYPE')
            order by id for share
            """).param("ids",ids).query(UUID.class).list().size()!=ids.size())
            throw new AuthFailure(409,"AMENITY_SCOPE");
        db.sql("delete from room_type_amenity where type_id=?").param(type).update();
        for (UUID id:ids)
            db.sql("insert into room_type_amenity values (?,?)").params(type,id).update();
    }
}
