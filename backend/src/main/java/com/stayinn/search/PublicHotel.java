package com.stayinn.search;

import com.stayinn.auth.AuthFailure;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
@RequiredArgsConstructor
class PublicHotel {
    private final JdbcClient db;

    record PublishedReview(String firstName,String stayMonth,int rating,String text) {}
    record ReviewPage(List<PublishedReview> items,int page,int size,String sort,int totalElements) {}

    ReviewPage reviews(UUID hotel,int page) {
        if (page<0) throw Criteria.invalid();
        require(hotel);
        var items=db.sql("""
            select first_name,to_char(stay_month,'FMMonth YYYY') stay_month,rating,feedback as text
            from stay_review where hotel_id=? order by published_at desc,booking_id limit 10 offset ?
            """).params(hotel,10L*page).query(PublishedReview.class).list();
        return new ReviewPage(items,page,10,"publishedAt,desc",rating(hotel).reviews());
    }

    record Summary(String rating,int reviews) {}

    private Summary rating(UUID hotel) {
        return db.sql("select round(average,1)::text rating,reviews from hotel_rating where hotel_id=?")
            .param(hotel).query(Summary.class).optional().orElse(new Summary(null,0));
    }

    record PublishedType(UUID id,String name,String description,int maxOccupancy,int maxAdults,int maxChildren) {}
    record GalleryImage(UUID id,UUID typeId) {}
    record HotelPage(Profile profile,List<String> amenities,List<PublishedType> types,List<GalleryImage> gallery,
                     String checkInTime,String checkOutTime,String cancellation,String rating,int reviewCount) {}

    HotelPage details(UUID hotel) {
        var profile=require(hotel);
        var amenities=db.sql("""
            select a.name from hotel_amenity h join amenity a on a.id=h.amenity_id
            where h.hotel_id=? order by a.name
            """).param(hotel).query(String.class).list();
        var types=db.sql("""
            select id,name,description,max_occupancy,max_adults,max_children from room_type
            where hotel_id=? and active order by name,id
            """).param(hotel).query(PublishedType.class).list();
        var gallery=db.sql("""
            select i.id,i.type_id from property_image i left join room_type t on i.type_id=t.id
            where i.hotel_id=? and (i.type_id is null or t.active)
            order by i.type_id nulls first,i.position
            """).param(hotel).query(GalleryImage.class).list();
        var summary=rating(hotel);
        return new HotelPage(profile,amenities,types,gallery,"12:00","11:00",
            "Cancel more than 24 hours before check-in for a full refund. Within 24 hours, including exactly 24 hours, "
            + "the first night is charged. Cancellation closes at actual check-in or 23:59 on arrival day, whichever is earlier.",
            summary.rating(),summary.reviews());
    }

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
