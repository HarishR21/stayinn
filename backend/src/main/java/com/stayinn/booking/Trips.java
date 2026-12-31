package com.stayinn.booking;

import com.stayinn.auth.AuthFailure;
import com.stayinn.search.StayOptions.StayQuote;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class Trips {
    private final JdbcClient db;
    private final ObjectMapper json;
    private final Clock clock;
    public record Trip(UUID bookingId,String bookingReference,String hotelName,LocalDate checkIn,LocalDate checkOut,
                       String state,String totalPrice,String amountDue,String method,Instant createdAt,Instant expiresAt,
                       boolean canCancel,String email,BookingInput selection,StayQuote quote,
                       String collected,String refundCommitted,String refunded,String retainedCharge,
                       boolean canChange,boolean datesChanged,PendingMove pendingMove,
                       Instant checkedOutAt,String checkoutRefund,String zone,boolean canReview,UUID cover) {}
    public record PendingMove(UUID moveId,Instant expiresAt,MovePricing.Plan plan) {}
    public record TripPage(List<Trip> items,int page,int size,long totalElements) {}
    private static final Map<String,List<String>> GROUPS=Map.of(
        "PENDING",List.of("PENDING_PAYMENT"),"UPCOMING",List.of("CONFIRMED"),"ACTIVE",List.of("CHECKED_IN"),
        "PAST",List.of("CHECKED_OUT"),"OTHERS",List.of("CANCELLED","EXPIRED","NO_SHOW"));
    private static final String OWNED=" from booking b join booked_stay s on b.id=s.booking_id where b.guest_id=:guest ";

    private static final String SELECT="""
        select b.*,s.*,
            (select i.id from property_image i join sellable_hotel h on h.id=i.hotel_id
             where i.hotel_id=s.hotel_id and i.type_id is null order by i.position limit 1) cover,
            s.state='CHECKED_OUT' and not exists(select from stay_review where booking_id=b.id) can_review,
            (select row_to_json(m) from (
                select id as "moveId",expires_at as "expiresAt",plan from stay_move
                where booking_id=b.id and status='HELD') m) pending_move,
            exists(select from stay_move where booking_id=b.id and status='APPLIED') dates_changed,
            (select coalesce(sum(amount),0.00) from payment_receipt where booking_id=b.id and applied)
              + coalesce((select amount from desk_receipt where booking_id=b.id),0.00) collected,
            (select coalesce(sum(committed),0.00) from payment_receipt where booking_id=b.id and applied)
              + coalesce((select amount from desk_refund where booking_id=b.id),0.00) refund_committed,
            (select coalesce(sum(r.amount),0.00) from payment_refund r join payment_receipt p using(payment_id)
                where p.booking_id=b.id and p.applied and r.status='PROCESSED')
              + coalesce((select amount from desk_refund where booking_id=b.id),0.00) refunded
        """;

    private Trip map(java.sql.ResultSet rs,int index) throws java.sql.SQLException {
        var expires=rs.getTimestamp("expires_at");
        var state=rs.getString("state");
        var pending=rs.getString("pending_move");
        boolean changed=rs.getBoolean("dates_changed");
        var cutoff=rs.getObject("arrival",LocalDate.class).atTime(12,0).atZone(ZoneId.of(rs.getString("zone"))).toInstant();
        return new Trip(rs.getObject("booking_id",UUID.class),rs.getString("reference"),rs.getString("hotel_name"),
            rs.getObject("arrival",LocalDate.class),rs.getObject("departure",LocalDate.class),state,
            rs.getString("total"),rs.getString("due"),rs.getString("method"),rs.getTimestamp("created_at").toInstant(),
            expires==null?null:expires.toInstant(),(state.equals("PENDING_PAYMENT")&&clock.instant().isBefore(expires.toInstant()))||state.equals("CONFIRMED")&&clock.instant().isBefore(rs.getTimestamp("no_show_at").toInstant()),
            rs.getString("email"),json.readValue(rs.getString("request_body"),BookingInput.class),
            json.readValue(rs.getString("quote"),StayQuote.class),rs.getString("collected"),rs.getString("refund_committed"),
            rs.getString("refunded"),rs.getString("retained_charge"),
            !changed && pending==null && state.equals("CONFIRMED") && clock.instant().isBefore(cutoff),
            changed,pending==null?null:json.readValue(pending,PendingMove.class),
            rs.getTimestamp("checked_out_at")==null?null:rs.getTimestamp("checked_out_at").toInstant(),
            rs.getString("checkout_refund"),rs.getString("zone"),rs.getBoolean("can_review"),rs.getObject("cover",UUID.class));
    }

    public Trip detail(UUID guest,UUID id) {
        return db.sql(SELECT+OWNED+" and b.id=:id").param("guest",guest).param("id",id)
            .query(this::map).optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
    }

    public TripPage list(UUID guest,String group,String state,int page) {
        var states=GROUPS.get(group);
        if(!state.isEmpty()) states=GROUPS.values().stream().anyMatch(values->values.contains(state))?List.of(state):null;
        if(page<0 || states==null) throw new AuthFailure(400,"VALIDATION_FAILED");
        var filter=OWNED+" and state in (:states)";
        var params=Map.of("guest",guest,"states",states);
        var count=db.sql("select count(*)"+filter).params(params).query(Long.class).single();
        var order=group.equals("UPCOMING")?"arrival asc":"created_at desc";
        var items=db.sql(SELECT+filter+" order by "+order+",b.id limit 10 offset :offset")
            .params(params).param("offset",10L*page).query(this::map).list();
        return new TripPage(items,page,10,count);
    }
}
