do $$
begin
 if (select count(*) from sellable_hotel)<>12 or (select count(*) from property_image)<>60
    or (select count(*) from booking)<>(select count(*) from plans)
    or (select count(distinct state) from booked_stay)<>7 then
    raise exception 'Demo coverage incomplete';
 end if;
 if exists(select from booked_stay s left join booking_history h using(booking_id,version)
          where h.next_state is distinct from s.state or s.retained_net<>s.commission+s.payout)
    or exists(select from payment_receipt r join booked_stay s using(booking_id)
          where r.amount-r.committed<>coalesce(s.retained_charge,s.total))
    or exists(select from booked_stay s where total<>(select sum((night->>'total')::numeric)
          from jsonb_array_elements(quote->'rooms') room cross join lateral jsonb_array_elements(room->'nights') night))
 then raise exception 'Demo settlement or history mismatch'; end if;
 if exists(select from room_commitment a join room_commitment b on a.room_id=b.room_id and a.id<b.id
          where a.released_at is null and b.released_at is null and a.arrival<b.departure and b.arrival<a.departure)
    or exists(select from room_commitment c join room_block b using(room_id)
          where c.released_at is null and c.arrival<b.ends and b.starts<c.departure)
    or exists(select from stays a join stays b on a.guest=b.guest and a.hotel=b.hotel and a.id<b.id
          where a.released is null and b.released is null and a.arrival<b.departure and b.arrival<a.departure)
 then raise exception 'Demo schedule conflict'; end if;
end $$;
