package com.stayinn.search;

import com.stayinn.auth.AuthFailure;
import com.stayinn.search.SearchInventory.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchTests {
    LocalDate date=LocalDate.of(2027,1,8);
    UUID city=UUID.randomUUID();

    Criteria query(String sort,String rating,int page) {
        return Criteria.parse(city,date,date.plusDays(1),new String[]{"2,0"},null,null,rating,List.of(),sort,page);
    }

    @Test void dateAndPartyBoundaries() {
        var q=query("totalPrice,asc",null,0);
        assertTrue(q.eligible(date.atTime(21,59)));
        assertFalse(q.eligible(date.atTime(22,0)));
        assertFalse(q.eligible(date.plusDays(1).atStartOfDay()));
        assertTrue(q.eligible(date.minusDays(179).atStartOfDay()));
        assertFalse(q.eligible(date.minusDays(180).atStartOfDay()));
        for (var rooms : List.of(new String[]{},new String[]{"0,0"},new String[]{"0,2"},
                new String[]{"1,-1"},new String[]{"2147483648,1"},new String[]{"1,0","1,0","1,0","1,0","1,0"}))
            assertThrows(AuthFailure.class,()->Criteria.parse(city,date,date.plusDays(1),rooms,null,null,null,List.of(),q.sort(),0));
        assertDoesNotThrow(()->Criteria.parse(city,date,date.plusDays(30),new String[]{"1,0","0,1","1,0","1,0"},
            "0","1.11",null,List.of(),q.sort(),0));
        for(int nights:new int[]{0,31}) assertThrows(AuthFailure.class,()->Criteria.parse(city,date,date.plusDays(nights),
            new String[]{"1,0"},null,null,null,List.of(),q.sort(),0));
        var p=new Criteria.Party(4,4);
        assertTrue(p.fits(8,8,4));
        assertFalse(new Criteria.Party(5,4).fits(8,8,4));
        assertFalse(new Criteria.Party(2,5).fits(8,8,4));
        assertFalse(new Criteria.Party(5,0).fits(8,4,4));
    }

    Offer offer(String name,int adults,int available) {
        return new Offer(new Type(UUID.randomUUID(),city,name,8,adults,4,BigDecimal.TEN),
            available,BigDecimal.TEN,BigDecimal.ONE,List.of(),List.of());
    }

    @Test void avoidsGreedyMismatchAndResolvesEqualPrices() {
        var a=offer("A",4,1);
        var b=offer("B",2,1);
        var two=new Criteria.Party(2,0);
        var three=new Criteria.Party(3,0);
        assertArrayEquals(new Offer[]{b,a},Recommendation.cheapest(List.of(two,three),List.of(a,b)).orElseThrow().rooms());
        assertArrayEquals(new Offer[]{a,b},Recommendation.cheapest(List.of(two,two),List.of(b,a)).orElseThrow().rooms());
        assertTrue(Recommendation.cheapest(List.of(three,three),List.of(a,b)).isEmpty());
    }

    @Test void ratingPrecisionNewAndPageTies() {
        var matches=new ArrayList<HotelSearch.Match>();
        for (int i=10;i>=0;i--) {
            var property=new Property(new UUID(0,i),i==10?"Alpha":"Beta","City","Road","UTC",null,null,0);
            var candidate=new Candidate(property,List.of(),List.of(offer("A",4,1)));
            var choice=Recommendation.cheapest(List.of(new Criteria.Party(2,0)),candidate.offers()).orElseThrow();
            matches.add(new HotelSearch.Match(candidate,choice,i==0?null:new BigDecimal(i==1?"3.99":"4"),i==0?0:1));
        }
        for (String sort:List.of("rating,asc","rating,desc")) {
            assertEquals(9,HotelSearch.page(query(sort,"4",0),matches).totalElements());
            assertEquals(10,HotelSearch.page(query(sort,null,0),matches).items().size());
            assertNull(HotelSearch.page(query(sort,null,1),matches).items().getFirst().rating());
        }
        var first=HotelSearch.page(query("totalPrice,desc",null,0),matches).items();
        assertEquals("Alpha",first.getFirst().name());
        assertEquals(new UUID(0,0),first.get(1).hotelId());
        assertEquals(new UUID(0,9),HotelSearch.page(query("totalPrice,asc",null,1),matches).items().getFirst().hotelId());
    }
}
