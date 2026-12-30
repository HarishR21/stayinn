package com.stayinn.search;

import com.stayinn.auth.AuthFailure;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

record Criteria(UUID city, LocalDate arrival, LocalDate departure, List<Party> rooms,
                BigDecimal min, BigDecimal max, BigDecimal rating, Set<UUID> amenities,
                String sort, int page) {
    record Party(int adults, int children) {
        boolean fits(int total, int adultLimit, int childLimit) {
            return adults <= adultLimit && children <= childLimit && (long) adults + children <= total;
        }
    }

    static AuthFailure invalid() { return new AuthFailure(400, "INVALID_SEARCH"); }

    static Criteria parse(UUID city, LocalDate arrival, LocalDate departure, String[] rooms,
                          String min, String max, String rating, List<UUID> amenities, String sort, int page) {
        if (rooms.length < 1 || rooms.length > 4 || page < 0 ||
            !Set.of("totalPrice,asc","totalPrice,desc","rating,asc","rating,desc").contains(sort))
            throw invalid();
        var parties = Arrays.stream(rooms).map(Criteria::party).toList();
        if (parties.stream().noneMatch(p -> p.adults > 0)) throw invalid();
        long nights = ChronoUnit.DAYS.between(arrival, departure);
        if (nights < 1 || nights > 30) throw invalid();
        var low = money(min);
        var high = money(max);
        if (low != null && high != null && low.compareTo(high) > 0) throw invalid();
        if (rating != null && !Set.of("3","3.0","3.5","4","4.0","4.5").contains(rating)) throw invalid();
        if (amenities.stream().anyMatch(Objects::isNull)) throw invalid();
        return new Criteria(city, arrival, departure, parties, low, high,
            rating == null ? null : new BigDecimal(rating), Set.copyOf(amenities), sort, page);
    }

    boolean eligible(LocalDateTime now) {
        var today = now.toLocalDate();
        return !arrival.isBefore(today) && !departure.isAfter(today.plusDays(180))
            && (!arrival.equals(today) || now.getHour() < 22);
    }

    private static Party party(String room) {
        if (!room.matches("[0-9]{1,10},[0-9]{1,10}")) throw invalid();
        try {
            var counts = room.split(",");
            var party = new Party(Integer.parseInt(counts[0]), Integer.parseInt(counts[1]));
            if (party.adults == 0 && party.children == 0) throw invalid();
            return party;
        } catch (NumberFormatException e) { throw invalid(); }
    }

    private static BigDecimal money(String value) {
        if (value == null) return null;
        if (!value.matches("[0-9]{1,18}([.][0-9]{1,2})?")) throw invalid();
        return new BigDecimal(value);
    }
}
