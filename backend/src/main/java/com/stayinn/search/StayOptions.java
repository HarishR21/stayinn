package com.stayinn.search;

import com.stayinn.search.SearchInventory.Offer;
import java.time.LocalDate;
import java.math.BigDecimal;
import com.stayinn.pricing.StayPricing;
import com.stayinn.coupon.*;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.auth.AuthFailure;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
@RequiredArgsConstructor
public class StayOptions {
    private final PublicHotel hotels;
    private final SearchInventory inventory;
    private final CouponService coupons;
    private final tools.jackson.databind.ObjectMapper json;

    public record NightPrice(LocalDate date,String base,String override,String weekend,String surcharge,
                      String reduction,String subtotal,String discount,String net,int gstPercent,String gst,String total) {
        static NightPrice of(SearchInventory.Stock stock,BigDecimal base,StayPricing.Night line) {
            return new NightPrice(stock.stayDate(),base.toPlainString(),stock.price()==null?null:stock.price().toPlainString(),
                exact(line.weekend()),exact(line.surcharge()),exact(line.reduction()),exact(line.subtotal()),
                exact(line.discount()),line.net().toPlainString(),line.gstPercent(),line.gst().toPlainString(),
                line.total().toPlainString());
        }

        NightPrice discounted(BigDecimal share) {
            var line=StayPricing.settle(new BigDecimal(override==null?base:override),new BigDecimal(weekend),
                new BigDecimal(surcharge),new BigDecimal(reduction),share);
            return new NightPrice(date,base,override,weekend,surcharge,reduction,subtotal,exact(share),
                line.net().toPlainString(),line.gstPercent(),line.gst().toPlainString(),line.total().toPlainString());
        }

        private static String exact(BigDecimal value) {
            var stripped=value.stripTrailingZeros();
            return stripped.setScale(Math.max(2,stripped.scale())).toPlainString();
        }
    }

    public record RoomOption(UUID roomTypeId,String name,List<String> amenities,String totalPrice,String gst,List<NightPrice> nights) {}
    record RoomChoices(int room,UUID selected,List<RoomOption> options) {}
    record Snapshot(Criteria criteria,List<Offer> offers) {}

    // Validate the original numeric value before conversion to prevent fractional counts being truncated.
    public record RequestedRoom(@NotNull UUID roomTypeId,@NotNull @PositiveOrZero @Digits(integer=10,fraction=0) BigDecimal adults,
                         @NotNull @PositiveOrZero @Digits(integer=10,fraction=0) BigDecimal children) {
        @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }
    }
    public record QuoteRequest(@NotNull LocalDate checkIn,@NotNull LocalDate checkOut,
                        @NotNull @Size(min=1,max=4) List<@Valid @NotNull RequestedRoom> rooms,
                        List<@NotNull UUID> amenityIds) {
        @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }
    }
    public record StayQuote(UUID quoteId,UUID hotelId,LocalDate checkIn,LocalDate checkOut,
                     List<RoomOption> rooms,String totalPrice,String gst) {}

    public record CouponPreview(String code,String discount,StayQuote original,StayQuote quote) {}

    CouponPreview preview(UUID guest,UUID hotel,String code,QuoteRequest request) {
        var original=quote(hotel,request);
        var lines=lines(original);
        var shares=coupons.preview(code,guest,(int)(request.checkOut.toEpochDay()-request.checkIn.toEpochDay()),lines);
        return discount(hotel,request,code,original,shares);
    }

    private List<Discount.Line> lines(StayQuote original) {
        var lines=new ArrayList<Discount.Line>();
        for (int i=0;i<original.rooms.size();i++)
            for (var night:original.rooms.get(i).nights)
                lines.add(new Discount.Line(night.date,i,new BigDecimal(night.subtotal)));
        return lines;
    }

    private CouponPreview discount(UUID hotel,QuoteRequest request,String code,StayQuote original,List<BigDecimal> shares) {
        var rooms=new ArrayList<RoomOption>();
        var total=BigDecimal.ZERO;
        var gst=BigDecimal.ZERO;
        var it=shares.iterator();
        for (var room:original.rooms) {
            var nights=room.nights.stream().map(n->n.discounted(it.next())).toList();
            var price=nights.stream().map(n->new BigDecimal(n.total)).reduce(BigDecimal.ZERO,BigDecimal::add);
            var tax=nights.stream().map(n->new BigDecimal(n.gst)).reduce(BigDecimal.ZERO,BigDecimal::add);
            total=total.add(price);
            gst=gst.add(tax);
            rooms.add(new RoomOption(room.roomTypeId,room.name,room.amenities,price.toPlainString(),tax.toPlainString(),nights));
        }
        var revised=new StayQuote(identity(hotel,request,rooms,CouponTerms.normalize(code)),hotel,request.checkIn,request.checkOut,rooms,total.toPlainString(),gst.toPlainString());
        return new CouponPreview(CouponTerms.normalize(code),shares.stream().reduce(BigDecimal.ZERO,BigDecimal::add)
            .setScale(2,java.math.RoundingMode.HALF_UP).toPlainString(),original,revised);
    }

    StayQuote quote(UUID hotel,QuoteRequest request) {
        var parties=request.rooms.stream().map(r->r.adults+","+r.children).toArray(String[]::new);
        return matchQuote(hotel,request,read(hotel,request.checkIn,request.checkOut,parties,request.amenityIds));
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public StayQuote replacement(UUID booking,UUID hotel,UUID city,QuoteRequest request,
                                 String code,CouponTerms terms,java.time.Instant now) {
        var parties=request.rooms.stream().map(r->r.adults+","+r.children).toArray(String[]::new);
        var q=Criteria.parse(city,request.checkIn,request.checkOut,parties,null,null,null,List.of(),"totalPrice,asc",0);
        var offers=inventory.load(q,hotel,booking).stream().findFirst().map(SearchInventory.Candidate::offers).orElse(List.of());
        var quote=matchQuote(hotel,request,new Snapshot(q,offers));
        if(terms==null) return quote;
        var lines=lines(quote);
        try {
            terms.check(now,Discount.sum(lines),Math.toIntExact(request.checkOut.toEpochDay()-request.checkIn.toEpochDay()),0,0);
        } catch(CouponTerms.Unavailable removed) {
            return quote;
        }
        return discount(hotel,request,code,quote,Discount.allocate(terms,lines)).quote();
    }

    private StayQuote matchQuote(UUID hotel,QuoteRequest request,Snapshot stay) {
        var required=request.rooms.stream().map(RequestedRoom::roomTypeId).toArray(UUID[]::new);
        var match=Recommendation.match(stay.criteria.rooms(),stay.offers,required)
            .orElseThrow(()->new AuthFailure(409,"ROOMS_UNAVAILABLE"));
        var rooms=Arrays.stream(match.rooms()).map(StayOptions::option).toList();
        return new StayQuote(identity(hotel,request,rooms,""),hotel,request.checkIn,request.checkOut,rooms,
            match.total().toPlainString(),match.gst().toPlainString());
    }

    // A comparison token, never a source of authority. Include every selected room-night in order.
    private UUID identity(UUID hotel,QuoteRequest request,List<RoomOption> rooms,String code) {
        return UUID.nameUUIDFromBytes(json.writeValueAsBytes(List.of(hotel,request,rooms,code)));
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public StayQuote accepted(UUID guest,UUID hotel,QuoteRequest request,String code,UUID acceptedId) {
        try {
            var current=code==null?quote(hotel,request):preview(guest,hotel,code,request).quote();
            if (!current.quoteId.equals(acceptedId)) throw new AuthFailure(409,"PRICE_CHANGED");
            return current;
        } catch (AuthFailure failure) {
            if ("ROOMS_UNAVAILABLE".equals(failure.getMessage())) throw new AuthFailure(409,"SOLD_OUT");
            throw failure;
        }
    }

    private Snapshot read(UUID hotel,LocalDate start,LocalDate end,String[] rooms,List<UUID> amenities) {
        var profile=hotels.require(hotel);
        var q=Criteria.parse(profile.cityId(),start,end,rooms,null,null,null,
            amenities==null?List.of():amenities,"totalPrice,asc",0);
        var offers=inventory.load(q,hotel).stream().findFirst().map(SearchInventory.Candidate::offers).orElse(List.of());
        return new Snapshot(q,offers);
    }

    static RoomOption option(Offer offer) {
        return new RoomOption(offer.type().id(),offer.type().name(),offer.amenities(),
            offer.total().toPlainString(),offer.gst().toPlainString(),offer.nights());
    }

    // Keep the largest still-feasible subset of explicit choices. Never fill an empty slot.
    private UUID[] retain(Snapshot stay,List<String> selected) {
        int size=stay.criteria.rooms().size();
        var requested=new UUID[size];
        int mask=0;
        for (String entry:selected) {
            if (!entry.matches("[1-4]:[a-fA-F0-9-]{36}")) throw Criteria.invalid();
            int i=entry.charAt(0)-'1';
            if (i>=size || requested[i]!=null) throw Criteria.invalid();
            try { requested[i]=UUID.fromString(entry.substring(2)); }
            catch (IllegalArgumentException ex) { throw Criteria.invalid(); }
            mask|=1<<i;
        }
        var best=new UUID[size];
        int kept=0;
        for (int subset=1;subset<=mask;subset++) {
            if ((subset & mask)!=subset || Integer.bitCount(subset)<=kept) continue;
            var required=requested.clone();
            for (int i=0;i<size;i++) if ((subset & (1<<i))==0) required[i]=null;
            if (Recommendation.match(stay.criteria.rooms(),stay.offers,required).isPresent()) {
                best=required;
                kept=Integer.bitCount(subset);
            }
        }
        return best;
    }

    List<RoomChoices> available(UUID hotel,LocalDate start,LocalDate end,String[] rooms,
                                List<UUID> amenities,List<String> selected) {
        var stay=read(hotel,start,end,rooms,amenities);
        var retained=retain(stay,selected==null?List.of():selected);
        var result=new ArrayList<RoomChoices>();
        for (int i=0;i<retained.length;i++) {
            var required=retained.clone();
            var options=new ArrayList<RoomOption>();
            for (var offer:stay.offers) {
                required[i]=offer.type().id();
                if (Recommendation.match(stay.criteria.rooms(),stay.offers,required).isPresent())
                    options.add(option(offer));
            }
            result.add(new RoomChoices(i+1,retained[i],options));
        }
        return result;
    }
}
