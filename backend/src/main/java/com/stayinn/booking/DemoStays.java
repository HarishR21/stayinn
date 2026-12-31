package com.stayinn.booking;

import com.stayinn.coupon.*;
import com.stayinn.pricing.StayPricing;
import com.stayinn.search.StayOptions.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import static java.math.BigDecimal.*;

final class DemoStays {
    private static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final Instant now;
    private final LocalDate today;
    private final Random random=new Random(731103);
    private final Set<Slot> busy=new HashSet<>();
    private final Map<Slot,Integer> sold=new HashMap<>(),blocked=new HashMap<>();
    private final Map<Slot,BigDecimal> overrides=new HashMap<>();
    private final Map<String,CouponTerms> coupons=new HashMap<>();
    private final List<Room> rooms=new ArrayList<>();
    private final List<Guest> people=new ArrayList<>();

    record Slot(UUID id, LocalDate date) {}
    record Guest(UUID id,String name,String mobile) {}
    record Room(UUID hotel,UUID id,UUID type,String name,BigDecimal base,int count,List<String> amenities) {}
    record Plan(int n,String state,LocalDate arrival,LocalDate departure,Instant created,int suite) {}

    DemoStays(JdbcTemplate db,ObjectMapper json,Instant now) {
        this.db=db;
        this.json=json;
        this.now=now;
        today=now.atZone(ZONE).toLocalDate();
    }

    void load(int count,int guests) {
        db.query("""
            select r.hotel_id,r.id,r.type_id,t.name,t.base_price,count(*) over(partition by t.id),
              (select json_agg(a.name order by a.name) from room_type_amenity m join amenity a on a.id=m.amenity_id
               where m.type_id=t.id)::text
            from physical_room r join room_type t on t.id=r.type_id join sellable_hotel h on h.id=r.hotel_id
            order by r.hotel_id,r.number
            """,rs->{rooms.add(new Room(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),
                rs.getString(4),rs.getBigDecimal(5),rs.getInt(6),List.of(json.readValue(rs.getString(7),String[].class))));});
        db.query("select id,full_name,right(mobile,10) from account where role='GUEST' order by mobile",
            rs->{people.add(new Guest(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3)));});
        db.query("select type_id,stay_date,price from price_override",rs->{
            overrides.put(new Slot(rs.getObject(1,UUID.class),rs.getObject(2,LocalDate.class)),rs.getBigDecimal(3));
        });
        db.query("select code,terms::text from coupon join coupon_audit on coupon_id=id",rs->{
            coupons.put(rs.getString(1),json.readValue(rs.getString(2),CouponTerms.class));
        });
        db.query("select room_id,type_id,starts,ends from room_block join physical_room r on r.id=room_id",
            (org.springframework.jdbc.core.RowCallbackHandler) rs->{
            for(var d=rs.getObject(3,LocalDate.class);d.isBefore(rs.getObject(4,LocalDate.class));d=d.plusDays(1)) {
                busy.add(new Slot(rs.getObject(1,UUID.class),d));
                blocked.merge(new Slot(rs.getObject(2,UUID.class),d),1,Integer::sum);
            }
        });
        db.execute("""
            create temp table plans(n int,id uuid,guest uuid,hotel uuid,arrival date,departure date,
              created timestamptz,state text,method text,body text,quote jsonb,total numeric,net numeric,
              first_total numeric,first_net numeric,coupon text,room_ids uuid[]) on commit drop
            """);
        var plans=new ArrayList<Plan>();
        for(int n=0;n<count;n++) plans.add(plan(n,count));
        plans.sort(Comparator.comparing(Plan::created));
        var rows=new ArrayList<Object[]>();
        for(var p:plans) rows.add(reserve(p,guests));
        db.batchUpdate("insert into plans values(?,?,?,?,?,?,?,?,?,?,?::jsonb,?,?,?,?,?,?::uuid[])",rows);
    }

    private Plan plan(int n,int count) {
        int nights=1+random.nextInt(3);
        int daysBack=(int)(today.toEpochDay()-today.minusMonths(2).toEpochDay());
        int forward=(int)(today.plusMonths(2).toEpochDay()-today.toEpochDay());
        int offset=1+random.nextInt(forward);
        int suite=-1;
        String state;
        if(n<4) state="PENDING_PAYMENT";
        else if(n<Math.max(6,count/50)) {
            state="CHECKED_IN";
            offset=-1;
            nights=n%3==0?1:3;
        } else if(n<count*52/100) {
            state="CHECKED_OUT";
            offset=n==Math.max(6,count/50)?-daysBack:-nights-1-random.nextInt(daysBack-nights);
        } else if(n<count*82/100) {
            state="CONFIRMED";
            int i=n-count*52/100;
            if(i==0) offset=forward;
            if(i>=1 && i<=12) offset=0;
            if(i==13) offset=1;
            // Fill one Suite category on day nine, leaving its fourth room free on day ten.
            if(i>=14 && i<18) {
                suite=i-14;
                offset=9;
                nights=suite==3?1:2;
            }
        } else if(n<count*92/100) {
            state="CANCELLED";
            offset=-1-random.nextInt(daysBack-1);
        } else if(n<count*96/100) {
            state="NO_SHOW";
            offset=-1-random.nextInt(daysBack-1);
        } else state="EXPIRED";
        var start=today.plusDays(offset);
        var created=start.minusDays(3+random.nextInt(28)).atTime(9,30).atZone(ZONE).toInstant();
        if(created.isAfter(now.minusSeconds(86400))) created=now.minusSeconds(86400+random.nextInt(604800));
        if(n<4) created=now.minusSeconds(n==0?480:60);
        if(suite>=0) created=now.minus(Duration.ofDays(45)).plusSeconds(suite*120L);
        return new Plan(n,state,start,start.plusDays(nights),created,suite);
    }

    private Object[] reserve(Plan p,int guests) {
        var dates=p.arrival.datesUntil(p.departure).toList();
        int first=random.nextInt(rooms.size());
        var guest=people.get(p.n<4?3:random.nextInt(guests));
        if(p.suite>=0) {
            first=rooms.indexOf(rooms.stream().filter(r->r.name.equals("Suite")).skip(p.suite).findFirst().orElseThrow());
            guest=people.get(p.suite);
        }
        for(int i=0;i<rooms.size();i++) {
            var r=rooms.get((first+i)%rooms.size());
            if(!free(r.id,dates)) continue;
            UUID visit=UUID.nameUUIDFromBytes((guest.id.toString()+r.hotel).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(!free(visit,dates)) continue;
            var chosen=new ArrayList<Room>();
            chosen.add(r);
            if(p.suite<0 && p.n%9==0) rooms.stream().filter(a->a.hotel.equals(r.hotel) && !a.id.equals(r.id) && free(a.id,dates))
                .findFirst().ifPresent(chosen::add);
            var row=price(p,guest,chosen,dates);
            // Keep the last Suite available to real guests. Only the generator skips this slot.
            if(p.suite==3) busy.add(new Slot(r.id,p.departure));
            if(!Set.of("EXPIRED","CANCELLED").contains(p.state)) {
                for(var date:dates) {
                    if(p.state.equals("NO_SHOW") && !date.equals(p.arrival)) break;
                    busy.add(new Slot(visit,date));
                    for(var room:chosen) {
                        busy.add(new Slot(room.id,date));
                        if(!p.state.equals("PENDING_PAYMENT")) sold.merge(new Slot(room.type,date),1,Integer::sum);
                    }
                }
            }
            return row;
        }
        throw new IllegalStateException("Insufficient continuous rooms for demo stay "+p.n);
    }

    private boolean free(UUID id,List<LocalDate> dates) {
        return dates.stream().noneMatch(d->busy.contains(new Slot(id,d)));
    }

    private Object[] price(Plan p,Guest guest,List<Room> chosen,List<LocalDate> dates) {
        var method=p.n%4==1 && Set.of("CHECKED_OUT","CHECKED_IN","CONFIRMED").contains(p.state)
            ?BookingInput.Method.PAY_AT_HOTEL:BookingInput.Method.ONLINE;
        var nights=new ArrayList<StayPricing.Night>();
        var lines=new ArrayList<Discount.Line>();
        for(var r:chosen) for(var d:dates) {
            var key=new Slot(r.type,d);
            var night=StayPricing.calculate(p.created.atZone(ZONE).toLocalDate(),p.arrival,d,r.base,
                overrides.get(key),r.count-blocked.getOrDefault(key,0),sold.getOrDefault(key,0),ZERO);
            nights.add(night);
            lines.add(new Discount.Line(d,chosen.indexOf(r),night.subtotal()));
        }
        String code=switch(p.n%7) {
            case 0 -> "WELCOME10";
            case 1 -> Discount.sum(lines).compareTo(valueOf(1500))>=0?"STAY500":null;
            case 2 -> dates.size()==3?"LONGSTAY15":null;
            default -> null;
        };
        var shares=code==null?Collections.nCopies(lines.size(),ZERO):Discount.allocate(coupons.get(code),lines);
        var options=new ArrayList<RoomOption>();
        var requests=new ArrayList<RequestedRoom>();
        BigDecimal total=ZERO,tax=ZERO;
        int i=0;
        for(var r:chosen) {
            requests.add(new RequestedRoom(r.type,valueOf(2),p.n%5==0?ONE:ZERO));
            var prices=new ArrayList<NightPrice>();
            BigDecimal sum=ZERO,gst=ZERO;
            for(var d:dates) {
                var night=nights.get(i);
                var x=StayPricing.settle(night.start(),night.weekend(),night.surcharge(),night.reduction(),shares.get(i++));
                var override=overrides.get(new Slot(r.type,d));
                prices.add(new NightPrice(d,r.base.toPlainString(),override==null?null:override.toPlainString(),
                    x.weekend().toPlainString(),x.surcharge().toPlainString(),x.reduction().toPlainString(),
                    x.subtotal().toPlainString(),x.discount().toPlainString(),x.net().toPlainString(),x.gstPercent(),
                    x.gst().toPlainString(),x.total().toPlainString()));
                sum=sum.add(x.total());
                gst=gst.add(x.gst());
            }
            total=total.add(sum);
            tax=tax.add(gst);
            options.add(new RoomOption(r.type,r.name,r.amenities,sum.toPlainString(),gst.toPlainString(),prices));
        }
        var hotel=chosen.getFirst().hotel;
        var quote=new StayQuote(UUID.randomUUID(),hotel,p.arrival,p.departure,options,total.toPlainString(),tax.toPlainString());
        var input=new BookingInput(hotel,new QuoteRequest(p.arrival,p.departure,requests,List.of()),quote.quoteId(),
            guest.name,guest.mobile,List.of(),null,code,method,true);
        input.validate();
        var amount=Settlement.from(quote,method);
        return new Object[]{p.n,UUID.nameUUIDFromBytes(("demo-stay-"+p.n).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
            guest.id,hotel,p.arrival,p.departure,Timestamp.from(p.created),p.state,method.name(),
            json.writeValueAsString(input),json.writeValueAsString(quote),total,amount.net(),amount.firstTotal(),
            amount.firstNet(),code,"{"+String.join(",",chosen.stream().map(r->r.id.toString()).toList())+"}"};
    }
}
