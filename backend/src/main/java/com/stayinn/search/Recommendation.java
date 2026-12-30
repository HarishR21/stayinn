package com.stayinn.search;

import com.stayinn.search.SearchInventory.Offer;
import java.math.BigDecimal;
import java.util.*;

record Recommendation(Offer[] rooms, BigDecimal total, BigDecimal gst) {
    // One bit per requested room. After each type keep only the cheapest
    // assignment for each subset. Later types have independent capacity.
    static Optional<Recommendation> cheapest(List<Criteria.Party> parties, List<Offer> offers) {
        return match(parties,offers,new UUID[parties.size()]);
    }

    static Optional<Recommendation> match(List<Criteria.Party> parties,List<Offer> offers,UUID[] required) {
        int full = (1 << parties.size()) - 1;
        var best = new Recommendation[full+1];
        best[0] = new Recommendation(new Offer[parties.size()],BigDecimal.ZERO,BigDecimal.ZERO);
        for (var offer : offers) {
            var type = offer.type();
            int compatible = 0;
            for (int i=0;i<parties.size();i++)
                if ((required[i]==null || required[i].equals(type.id())) &&
                    parties.get(i).fits(type.maxOccupancy(),type.maxAdults(),type.maxChildren())) compatible |= 1 << i;
            // Descend so this type is consumed at most once per assignment.
            for (int mask=full-1;mask>=0;mask--) {
                if (best[mask]==null) continue;
                int available = compatible & ~mask;
                for (int add=available;add>0;add=(add-1)&available) {
                    int count = Integer.bitCount(add);
                    if (count > offer.available()) continue;
                    var next = best[mask].include(offer,add,count);
                    if (next.betterThan(best[mask|add])) best[mask|add] = next;
                }
            }
        }
        return Optional.ofNullable(best[full]);
    }

    private Recommendation include(Offer offer,int mask,int count) {
        var assigned = rooms.clone();
        for (int i=0;i<rooms.length;i++) if ((mask & (1<<i))!=0) assigned[i]=offer;
        var quantity = BigDecimal.valueOf(count);
        return new Recommendation(assigned,total.add(offer.total().multiply(quantity)),gst.add(offer.gst().multiply(quantity)));
    }

    private boolean betterThan(Recommendation other) {
        if (other==null || total.compareTo(other.total)!=0) return other==null || total.compareTo(other.total)<0;
        for (int i=0;i<rooms.length;i++) {
            if (rooms[i]==other.rooms[i]) continue;
            var a=rooms[i].type();
            var b=other.rooms[i].type();
            int name=a.name().compareTo(b.name());
            if (name!=0) return name<0;
            if (!a.id().equals(b.id())) return a.id().toString().compareTo(b.id().toString())<0;
        }
        return false;
    }
}
