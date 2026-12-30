package com.stayinn.search;

import com.stayinn.auth.AuthFailure;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PublicHotel {
    private final JdbcClient db;

    record Profile(UUID id,UUID cityId,String name,String description,String address,String pin,
                   String city,String state,String zone) {}

    Profile require(UUID hotel) {
        return db.sql("""
            select h.id,c.id city_id,h.name,h.profile->>'description' description,h.profile->>'address' address,
                h.profile->>'pin' pin,c.name city,c.state,h.zone
            from sellable_hotel s join hotel h on h.id=s.id join city c on c.id=s.city_id where s.id=?
            """).param(hotel).query(Profile.class).optional()
            .orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
    }
}
