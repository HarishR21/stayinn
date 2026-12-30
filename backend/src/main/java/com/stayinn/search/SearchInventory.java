package com.stayinn.search;

import com.stayinn.inventory.StayCapacity;
import com.stayinn.pricing.StayPricing;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class SearchInventory {
    private final JdbcClient db;
    private final StayCapacity capacity;
    private final Clock clock;

    record Property(UUID id,String name,String city,String address,String zone,UUID cover) {}
    record Type(UUID id,UUID hotelId,String name,int maxOccupancy,int maxAdults,int maxChildren,BigDecimal basePrice) {}
    record Feature(UUID target,UUID id,String name) {}
    record Stock(UUID typeId,LocalDate stayDate,int sellable,int held,int sold,BigDecimal price) {}
    record Offer(Type type,int available,BigDecimal total,BigDecimal gst,List<String> amenities,List<StayOptions.NightPrice> nights) {}
    record Candidate(Property hotel,List<String> amenities,List<Offer> offers) {}

    List<Candidate> load(Criteria q) {
        return load(q,null);
    }

    List<Candidate> load(Criteria q,UUID hotelId) {
        return load(q,hotelId,null);
    }

    List<Candidate> load(Criteria q,UUID hotelId,UUID original) {
        var now = clock.instant();
        var active = db.sql("select active from city where id=?").param(q.city()).query(Boolean.class).optional();
        if (original==null && !active.orElse(false)) throw Criteria.invalid();
        var selection = """
            select h.id,h.name,c.name city,h.profile->>'address' address,h.zone,
              (select id from property_image where hotel_id=h.id and type_id is null order by position limit 1) cover
            from sellable_hotel s join hotel h on h.id=s.id join city c on c.id=s.city_id where c.id=?
            """;
        if(original!=null) {
            Objects.requireNonNull(hotelId);
            selection=selection.replace("sellable_hotel s join hotel h on h.id=s.id","hotel h");
        }
        var query = hotelId==null ? db.sql(selection).param(q.city())
            : db.sql(selection+" and h.id=?").params(q.city(),hotelId);
        var hotels = query.query(Property.class).list();
        if (hotels.isEmpty()) {
            if (!q.eligible(LocalDateTime.ofInstant(now,ZoneId.of("Asia/Kolkata")))) throw Criteria.invalid();
            return List.of();
        }
        var dates = new HashMap<UUID,LocalDate>();
        for (var hotel : hotels) {
            var local = LocalDateTime.ofInstant(now,ZoneId.of(hotel.zone));
            if (q.eligible(local)) dates.put(hotel.id,local.toLocalDate());
        }
        if (dates.isEmpty()) throw Criteria.invalid();
        var features = db.sql("""
            select hotel_id target,a.id,a.name from hotel_amenity h join amenity a on a.id=h.amenity_id
            where hotel_id in (:ids) and a.scope in ('HOTEL','BOTH')
            union all
            select t.id,a.id,a.name from room_type_amenity r join amenity a on a.id=r.amenity_id
            join room_type t on t.id=r.type_id where t.hotel_id in (:ids) and a.scope in ('ROOM_TYPE','BOTH')
            order by name
            """).param("ids",dates.keySet()).query(Feature.class).list().stream()
            .collect(Collectors.groupingBy(Feature::target));
        var types = db.sql("""
            select id,hotel_id,name,max_occupancy,max_adults,max_children,base_price
            from room_type where active and hotel_id in (:ids) order by name,id
            """).param("ids",dates.keySet()).query(Type.class).list().stream()
            .filter(t -> q.rooms().stream().anyMatch(p -> p.fits(t.maxOccupancy,t.maxAdults,t.maxChildren)))
            .filter(t -> q.amenities().stream().allMatch(id -> has(features,t.hotelId,id) || has(features,t.id,id)))
            .toList();
        if (types.isEmpty()) return List.of();
        var stockSql = """
            select n.type_id,n.stay_date,total-blocked sellable,held,sold,p.price
            from nightly_inventory n left join price_override p using(type_id,stay_date)
            where n.type_id in (:ids) and n.stay_date>=:start and n.stay_date<:end and total-blocked>held+sold
            """;
        if(original!=null) stockSql="""
            select n.type_id,n.stay_date,total-blocked sellable,held,sold-own.rooms sold,p.price
            from nightly_inventory n left join price_override p using(type_id,stay_date)
            cross join lateral (
                select count(*)::int rooms from room_commitment c where c.booking_id=:original
                and c.type_id=n.type_id and c.released_at is null and c.hold_until is null
                and c.arrival<=n.stay_date and c.departure>n.stay_date
            ) own
            where n.type_id in (:ids) and n.stay_date>=:start and n.stay_date<:end
              and total-blocked>held+sold-own.rooms
            """;
        var stockQuery=db.sql(stockSql);
        if(original!=null) stockQuery.param("original",original);
        var stock=stockQuery.param("ids",types.stream().map(Type::id).toList()).param("start",q.arrival())
            .param("end",q.departure()).query(Stock.class).list().stream().collect(Collectors.groupingBy(Stock::typeId));
        var limits = new HashMap<UUID,Integer>();
        stock.forEach((id,nights) -> {
            if (nights.size()==q.departure().toEpochDay()-q.arrival().toEpochDay())
                limits.put(id,Math.min(q.rooms().size(),nights.stream().mapToInt(n -> n.sellable-n.held-n.sold).min().orElseThrow()));
        });
        var free = capacity.capacities(limits,q.arrival(),q.departure(),original);
        var offers = new HashMap<UUID,List<Offer>>();
        for (var type : types) {
            if (!free.containsKey(type.id)) continue;
            var total = BigDecimal.ZERO;
            var tax = BigDecimal.ZERO;
            var breakdown = new ArrayList<StayOptions.NightPrice>();
            for (var n : stock.get(type.id)) {
                var line = StayPricing.calculate(dates.get(type.hotelId),q.arrival(),n.stayDate,type.basePrice,
                    n.price,n.sellable,n.sold,BigDecimal.ZERO);
                total = total.add(line.total());
                tax = tax.add(line.gst());
                if (hotelId!=null) breakdown.add(StayOptions.NightPrice.of(n,type.basePrice,line));
            }
            breakdown.sort(Comparator.comparing(StayOptions.NightPrice::date));
            offers.computeIfAbsent(type.hotelId,k -> new ArrayList<>())
                .add(new Offer(type,free.get(type.id),total,tax,names(features,type.id),breakdown));
        }
        return hotels.stream().filter(h -> offers.containsKey(h.id))
            .map(h -> new Candidate(h,names(features,h.id),offers.get(h.id))).toList();
    }

    private static boolean has(Map<UUID,List<Feature>> features,UUID target,UUID id) {
        return features.getOrDefault(target,List.of()).stream().anyMatch(f -> f.id.equals(id));
    }

    private static List<String> names(Map<UUID,List<Feature>> features,UUID target) {
        return features.getOrDefault(target,List.of()).stream().map(Feature::name).toList();
    }
}
