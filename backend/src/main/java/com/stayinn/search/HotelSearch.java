package com.stayinn.search;

import java.math.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class HotelSearch {
    private final SearchInventory inventory;
    public record SuggestedRoom(UUID typeId,String name,List<String> amenities) {}
    public record HotelCard(UUID hotelId,String name,String city,String address,UUID cover,List<String> amenities,
                            String rating,int reviewCount,List<SuggestedRoom> recommendation,int roomCount,
                            int nights,String totalPrice,String gst) {}
    public record SearchPage(List<HotelCard> items,int page,int size,String sort,int totalElements) {}

    record Match(SearchInventory.Candidate candidate,Recommendation choice,BigDecimal average,int reviews) {
        HotelCard card(Criteria q) {
            var hotel = candidate.hotel();
            var rooms = Arrays.stream(choice.rooms())
                .map(o -> new SuggestedRoom(o.type().id(),o.type().name(),o.amenities())).toList();
            return new HotelCard(hotel.id(),hotel.name(),hotel.city(),hotel.address(),hotel.cover(),candidate.amenities(),
                average==null ? null : average.setScale(1,RoundingMode.HALF_UP).toPlainString(),reviews,rooms,rooms.size(),
                (int)(q.departure().toEpochDay()-q.arrival().toEpochDay()),choice.total().toPlainString(),choice.gst().toPlainString());
        }
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public SearchPage search(Criteria q) {
        var matches = new ArrayList<Match>();
        for (var candidate : inventory.load(q)) {
            // No review publications exist until the reviews workflow is available.
            Recommendation.cheapest(q.rooms(),candidate.offers())
                .ifPresent(choice -> matches.add(new Match(candidate,choice,null,0)));
        }
        return page(q,matches);
    }

    static SearchPage page(Criteria q,List<Match> matches) {
        Comparator<BigDecimal> order = q.sort().endsWith(",asc") ? Comparator.naturalOrder() : Comparator.reverseOrder();
        Comparator<Match> sort = q.sort().startsWith("rating")
            ? Comparator.comparing(Match::average,Comparator.nullsLast(order))
            : Comparator.comparing(m -> m.choice.total(),order);
        var sorted = matches.stream()
            .filter(m -> q.rating()==null || m.average!=null && m.average.compareTo(q.rating())>=0)
            .filter(m -> q.min()==null || m.choice.total().compareTo(q.min())>=0)
            .filter(m -> q.max()==null || m.choice.total().compareTo(q.max())<=0)
            .sorted(sort.thenComparing(m -> m.candidate.hotel().name()).thenComparing(m -> m.candidate.hotel().id().toString()))
            .toList();
        return new SearchPage(sorted.stream().skip(10L*q.page()).limit(10).map(m -> m.card(q)).toList(),
            q.page(),10,q.sort(),sorted.size());
    }
}
