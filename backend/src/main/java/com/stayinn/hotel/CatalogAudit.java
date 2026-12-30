package com.stayinn.hotel;

import java.sql.Timestamp;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class CatalogAudit {
    private final JdbcClient db;

    CityService.City record(UUID actor,String action,CityService.City city) {
        db.sql("""
            insert into catalog_audit(actor_id,target_id,action,occurred_at,version,name,state,active)
            values (?,?,?,?,?,?,?,?)
            """).params(actor,city.id(),action,Timestamp.from(city.updatedAt()),city.version(),
                city.name(),city.state(),city.active()).update();
        return city;
    }

    AmenityService.Amenity record(UUID actor,String action,AmenityService.Amenity item) {
        db.sql("""
            insert into catalog_audit(actor_id,target_id,action,occurred_at,version,name,scope)
            values (?,?,?,?,?,?,?)
            """).params(actor,item.id(),action,Timestamp.from(item.updatedAt()),item.version(),
                item.name(),item.scope().name()).update();
        return item;
    }
}
