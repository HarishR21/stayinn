package com.stayinn.search;

import com.stayinn.search.SearchInventory.Offer;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class StayOptions {
    private final PublicHotel hotels;
    private final SearchInventory inventory;

    record RoomOption(UUID roomTypeId,String name,List<String> amenities,String totalPrice,String gst) {}
    record RoomChoices(int room,List<RoomOption> options) {}
    record Snapshot(Criteria criteria,List<Offer> offers) {}

    Snapshot read(UUID hotel,LocalDate start,LocalDate end,String[] rooms,List<UUID> amenities) {
        var profile=hotels.require(hotel);
        var q=Criteria.parse(profile.cityId(),start,end,rooms,null,null,null,
            amenities==null?List.of():amenities,"totalPrice,asc",0);
        var offers=inventory.load(q,hotel).stream().findFirst().map(SearchInventory.Candidate::offers).orElse(List.of());
        return new Snapshot(q,offers);
    }

    static RoomOption option(Offer offer) {
        return new RoomOption(offer.type().id(),offer.type().name(),offer.amenities(),
            offer.total().toPlainString(),offer.gst().toPlainString());
    }

    List<RoomChoices> available(Snapshot stay) {
        var result=new ArrayList<RoomChoices>();
        for (var party:stay.criteria.rooms()) {
            var options=stay.offers.stream().filter(o->party.fits(o.type().maxOccupancy(),
                o.type().maxAdults(),o.type().maxChildren())).map(StayOptions::option).toList();
            result.add(new RoomChoices(result.size()+1,options));
        }
        return result;
    }
}
