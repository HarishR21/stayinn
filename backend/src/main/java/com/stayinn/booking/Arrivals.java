package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.inventory.ArrivalRooms;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class Arrivals {
    private final JdbcClient db;
    private final ArrivalRooms rooms;
    private final BookingHistory history;
    private final Clock clock;
    public enum Tender { CASH, UPI, CARD }
    public record DeskPayment(@NotNull @Pattern(regexp="[0-9]{1,18}\\.[0-9]{2}") String amount,
        @NotNull Tender method,@Size(max=80) String reference) {}
    public record Assignment(@NotNull UUID commitmentId,@NotNull UUID roomId,
                             List<@NotBlank @Size(max=100) String> occupants) {
        public Assignment(UUID commitmentId,UUID roomId) { this(commitmentId,roomId,List.of()); }
        public Assignment {
            occupants=occupants==null?List.of():occupants;
        }
    }
    public record CheckIn(@NotNull Integer version,@NotEmpty @Size(max=4) List<@NotNull @Valid Assignment> assignments,
                          @Valid DeskPayment payment) {}
    public record DeskResult(String state,Instant occurredAt,UUID receiptId) {}
    record Stay(String state,int version,LocalDate arrival,String zone,BigDecimal due,String method,Instant noShowAt) {}

    Stay lock(UUID actor,UUID hotel,UUID id) {
        var stay=db.sql("""
            select s.state,s.version,s.arrival,s.zone,s.due,s.method,s.no_show_at from booked_stay s
            join hotel h on h.id=s.hotel_id join account a on a.id=h.owner_id
            where s.booking_id=? and h.id=? and h.owner_id=? and a.status='ACTIVE'
            and h.status in ('APPROVED','SUSPENDED') for update of s
            """).params(id,hotel,actor).query(Stay.class).optional()
            .orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
        // Maintenance locks the owner before inventory. Acquire the receipt/audit FK lock
        // here so a concurrent block cannot hold the owner while waiting on our room type.
        db.sql("select id from account where id=? and status='ACTIVE' for share")
            .param(actor).query(UUID.class).optional().orElseThrow(()->new AuthFailure(403,"ACCESS_DENIED"));
        return stay;
    }

    static boolean open(LocalDate arrival,String zone,Instant instant) {
        var local=instant.atZone(ZoneId.of(zone));
        return local.toLocalDate().equals(arrival) && !local.toLocalTime().isBefore(LocalTime.NOON)
            && local.toLocalTime().isBefore(LocalTime.of(23,59));
    }

    private Instant eligible(Stay stay) {
        var now=clock.instant();
        if(!stay.state.equals("CONFIRMED") || !now.isBefore(stay.noShowAt) || !open(stay.arrival,stay.zone,now))
            throw new AuthFailure(409,"INVALID_TRANSITION");
        return now;
    }

    public List<ArrivalRooms.RoomChoice> options(UUID actor,UUID hotel,UUID id,List<UUID> selected) {
        var stay=lock(actor,hotel,id);
        eligible(stay);
        return rooms.plan(hotel,id,selected,null);
    }

    public DeskResult checkIn(UUID actor,UUID hotel,UUID id,CheckIn input) {
        var stay=lock(actor,hotel,id);
        eligible(stay);
        if(input.version!=stay.version) throw new AuthFailure(409,"INVALID_TRANSITION");
        var chosen=new HashMap<UUID,UUID>();
        for(var pair:input.assignments)
            if(chosen.put(pair.commitmentId,pair.roomId)!=null) throw new AuthFailure(400,"VALIDATION_FAILED");
        rooms.plan(hotel,id,List.of(),chosen);
        for(var pair:input.assignments) {
            if(pair.occupants.isEmpty()) continue;
            int capacity=db.sql("select adults+children from room_commitment where id=? and booking_id=? and fixed")
                .params(pair.commitmentId,id).query(Integer.class).single();
            if(pair.occupants.size()>capacity) throw new AuthFailure(400,"VALIDATION_FAILED");
            int position=0;
            for(String name:pair.occupants) {
                if(name.chars().anyMatch(Character::isISOControl)) throw new AuthFailure(400,"VALIDATION_FAILED");
                db.sql("insert into room_occupant(commitment_id,position,full_name) values (?,?,?)")
                    .params(pair.commitmentId,++position,name.strip()).update();
            }
        }
        var now=eligible(stay);
        var receipt=collect(actor,id,stay,input.payment,now);
        db.sql("""
            update booked_stay set state='CHECKED_IN',checked_in_at=?,due=0,version=version+1 where booking_id=?
            """).params(Timestamp.from(now),id).update();
        db.sql("""
            insert into booking_history(booking_id,version,occurred_at,actor_type,actor_id,previous_state,next_state,trigger_name)
            values (?,?,?,'PARTNER',?,'CONFIRMED','CHECKED_IN','CHECK_IN')
            """).params(id,stay.version+1,Timestamp.from(now),actor).update();
        history.deskNotification(id,true);
        return new DeskResult("CHECKED_IN",now,receipt);
    }

    public DeskResult debt(UUID actor,UUID hotel,UUID id,int version,DeskPayment payment) {
        var stay=lock(actor,hotel,id);
        if(!Set.of("CANCELLED","NO_SHOW").contains(stay.state) || stay.version!=version)
            throw new AuthFailure(409,"INVALID_TRANSITION");
        var now=clock.instant();
        var receipt=collect(actor,id,stay,payment,now);
        db.sql("update booked_stay set due=0 where booking_id=?").param(id).update();
        return new DeskResult(stay.state,now,receipt);
    }

    private UUID collect(UUID actor,UUID id,Stay stay,DeskPayment payment,Instant now) {
        if(stay.due.signum()==0 && payment==null) return null;
        if(payment==null || stay.due.signum()==0 || !"PAY_AT_HOTEL".equals(stay.method)
            || stay.due.compareTo(new BigDecimal(payment.amount))!=0)
            throw new AuthFailure(409,"DESK_BALANCE_CHANGED");
        var receipt=UUID.randomUUID();
        db.sql("""
            insert into desk_receipt(id,booking_id,amount,method,reference,actor_id,received_at)
            values (?,?,?,?,?,?,?)
            """).params(receipt,id,stay.due,payment.method.name(),payment.reference,actor,Timestamp.from(now)).update();
        history.guestMessage(id,"PAYMENT_SUCCESS","Payment received","The hotel recorded your payment of INR "+stay.due.toPlainString()+".");
        return receipt;
    }
}
