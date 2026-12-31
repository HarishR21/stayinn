-- Build the accepted financial snapshot and a chronological chain of transitions.
create temp table stays on commit drop as
with rules as (
 select p.*,h.owner_id,h.name,h.commission rate,a.email,a.full_name,
  'STY-'||lpad((n+1000000000)::text,10,'0') ref,
  (arrival+time '23:59')::timestamptz cutoff,
  (arrival+time '13:15')::timestamptz arrived,
  (case when early then arrival+1 else departure end + time '10:00')::timestamptz left_at,
  early,
  state in ('CHECKED_IN','CHECKED_OUT') occupied,
  state='NO_SHOW' or (state='CANCELLED' and n%2=1) or (early and n%2=0) partial,
  state='EXPIRED' or (state='CANCELLED' and n%2=0) waived
 from plans p join hotel h on h.id=p.hotel join account a on a.id=p.guest
 cross join lateral (select state='CHECKED_OUT' and departure>arrival+1 and n%10 in (0,3) as early) e
), settled as (
 select *,case when partial then first_net when waived then 0 else net end retained,
  case when partial then first_total when waived then 0 when state='CHECKED_OUT' then total end charge,
  case state when 'EXPIRED' then created+interval '10 minutes' when 'NO_SHOW' then cutoff
   when 'CANCELLED' then case when partial then arrived-interval '9 hours' else created+interval '1 hour' end
   when 'CHECKED_OUT' then left_at end released,
  case when method='ONLINE' and state not in ('PENDING_PAYMENT','EXPIRED') then 2 else 1 end
    +case when occupied then 1 else 0 end
    +case when state in ('CHECKED_OUT','EXPIRED','NO_SHOW','CANCELLED') then 1 else 0 end ver
 from rules
) select *,round(retained*rate/100,2) fee from settled;

insert into booking select id,guest,ref,gen_random_uuid(),body from stays;
insert into booked_stay(booking_id,hotel_id,arrival,departure,zone,hotel_name,created_at,no_show_at,expires_at,
 state,version,method,quote,coupon_terms,email,total,first_total,first_net,retained_net,commission_rate,commission,
 payout,due,retained_charge,checked_in_at,checked_out_at,used_until,checkout_refund)
select s.id,hotel,arrival,departure,'Asia/Kolkata',name,created,cutoff,
 case when method='ONLINE' then created+interval '10 minutes' end,state,ver,method,quote,ca.terms,email,total,
 first_total,first_net,retained,rate,fee,retained-fee,
 case when state='PENDING_PAYMENT' or (state='CONFIRMED' and method='PAY_AT_HOTEL') then total else 0 end,
 charge,case when occupied then arrived end,case when state='CHECKED_OUT' then left_at end,
 case when state='CHECKED_OUT' then left_at::date end,case when state='CHECKED_OUT' then total-charge end
from stays s left join coupon_audit ca on ca.coupon_id=pg_temp.sid(s.coupon);

insert into booking_history
select id,1,created,'GUEST',guest,null,case method when 'ONLINE' then 'PENDING_PAYMENT' else 'CONFIRMED' end,method from stays
union all select id,2,created+interval '1 minute','GUEST',guest,'PENDING_PAYMENT','CONFIRMED','PAYMENT_CAPTURED'
 from stays where method='ONLINE' and state not in ('PENDING_PAYMENT','EXPIRED')
union all select id,case method when 'ONLINE' then 3 else 2 end,arrived,'PARTNER',owner_id,'CONFIRMED','CHECKED_IN','CHECK_IN'
 from stays where occupied
union all select id,ver,released,case state when 'CHECKED_OUT' then 'PARTNER' when 'CANCELLED' then 'GUEST' else 'SYSTEM' end,
 case state when 'CHECKED_OUT' then owner_id when 'CANCELLED' then guest end,
 case state when 'CHECKED_OUT' then 'CHECKED_IN' when 'EXPIRED' then 'PENDING_PAYMENT' else 'CONFIRMED' end,state,
 case state when 'CHECKED_OUT' then case when partial then 'CHECK_OUT_REFUND' else 'CHECK_OUT' end
 when 'EXPIRED' then 'HOLD_TIMEOUT' when 'CANCELLED' then 'GUEST_CANCEL' else 'ARRIVAL_CUTOFF' end
 from stays where released is not null;

insert into coupon_use
select id,pg_temp.sid(coupon),guest,case state when 'EXPIRED' then 'RELEASED' when 'PENDING_PAYMENT' then 'RESERVED' else 'CONSUMED' end,
 case when method='ONLINE' then created+interval '10 minutes' end from stays where coupon is not null;

insert into room_commitment(id,booking_id,type_id,room_id,arrival,departure,adults,children,fixed,hold_until,released_at,snapshot,booking_reference,assigned_number)
select gen_random_uuid(),s.id,r.type_id,r.id,arrival,case when early then arrival+1 else departure end,2,case when n%5=0 then 1 else 0 end,occupied,
 case when state='PENDING_PAYMENT' then created+interval '10 minutes' end,released,
 jsonb_build_object('position',pos,'room',quote->'rooms'->(pos::int-1)),ref,case when occupied then r.number end
from stays s cross join lateral unnest(room_ids) with ordinality rooms(room,pos) join physical_room r on r.id=room;
insert into room_occupant select c.id,1,s.full_name from room_commitment c join stays s on s.id=c.booking_id where fixed;

insert into nightly_inventory
with counts as (
 select type_id,day::date d,count(*) filter(where state='PENDING_PAYMENT') held,
 count(*) filter(where state not in ('PENDING_PAYMENT','CANCELLED','EXPIRED') and (state<>'NO_SHOW' or day=s.arrival)) sold
 from room_commitment r join stays s on s.id=r.booking_id
 cross join lateral generate_series(r.arrival,r.departure-1,interval '1 day') day group by 1,2
), blocks as (
 select type_id,day::date d,count(*) qty from room_block b join physical_room r on r.id=b.room_id
 cross join lateral generate_series(starts,ends-1,interval '1 day') day group by 1,2
)
select r.type_id,d,total,coalesce(qty,0),coalesce(held,0),coalesce(sold,0)
from (select type_id,count(*) total from physical_room group by type_id)r
cross join (select current_date+i d from generate_series(-65,179)i) days
left join counts using(type_id,d) left join blocks using(type_id,d);
update hotel set inventory_prepared_on=current_date;

-- The payment history and reserved refund portions are maintained by V17/V18 triggers.
insert into payment_attempt(id,booking_id,amount,status,created_at,updated_at,next_poll_at)
select pg_temp.sid('attempt'||n),id,total,'OPEN',created,created,null from stays
where method='ONLINE' and state<>'PENDING_PAYMENT';
update payment_attempt a set status=case when s.state='EXPIRED' then 'FAILED' else 'CAPTURED' end,
 failure=case when s.state='EXPIRED' then 'PAYMENT_FAILED' end,updated_at=s.created+interval '1 minute'
 from stays s where a.booking_id=s.id;
insert into payment_receipt(payment_id,attempt_id,booking_id,amount,applied,received_at)
select 'demo_pay_'||booking_id,id,booking_id,amount,true,updated_at from payment_attempt where status='CAPTURED';
insert into payment_refund(id,payment_id,amount,reason,status,created_at,updated_at,stay_version)
select gen_random_uuid(),'demo_pay_'||id,total-charge,case when early then 'EARLY_CHECKOUT' else state end,'REQUESTED',released,released,ver
from stays where method='ONLINE' and state in ('CANCELLED','NO_SHOW','CHECKED_OUT') and total>charge;
update payment_refund set status='PROCESSED',provider_id='demo_rfnd_'||id,updated_at=created_at+interval '1 minute'
where payment_id like 'demo%';
insert into desk_receipt
select gen_random_uuid(),id,total,'CASH',null,owner_id,arrived from stays where occupied and method='PAY_AT_HOTEL';

insert into stay_review
select id,hotel,split_part(full_name,' ',1),date_trunc('month',arrival)::date,
 (array[5,4,5,3,4,5,4,2,5,4,5,5,4])[(n%13)+1],
 (array['I would stay here again.','The room was quiet and the desk team was helpful.',
 'The location made getting around easy.','Breakfast was good but the room was a little noisy.',
 'Comfortable beds and quick check-in.','We appreciated the help with our luggage.',
 'Good value for this neighbourhood.','We had to wait too long for fresh towels.',
 'The team made us feel at home.','A convenient base for a short visit.',
 'Spotless room and a warm welcome.','Check-in was quick even with our luggage.',
 'The room was comfortable and the staff were friendly.'])[(n%13)+1],left_at+interval '4 hours'
from stays where state='CHECKED_OUT' and n%2=0;

insert into notification_event
select gen_random_uuid(),'BOOKING_'||next_state,booking_id,occurred_at,
 'Booking '||lower(replace(next_state,'_',' ')),s.ref||' at '||s.name||' was '||lower(replace(next_state,'_',' '))||'.'
from booking_history join stays s on s.id=booking_id where next_state<>'PENDING_PAYMENT';
insert into notification_delivery(event_id,recipient,channel,due_at,status)
select e.id,u,'INBOX',occurred_at,'SENT' from notification_event e join stays s on s.id=e.target_id
cross join lateral unnest(case when e.event_type in ('BOOKING_EXPIRED','BOOKING_CHECKED_IN','BOOKING_CHECKED_OUT')
 then array[guest] else array[guest,owner_id] end)u;
insert into inbox_message
select gen_random_uuid(),event_id,recipient,due_at,case when due_at<now()-interval '7 days' then due_at+interval '1 day' end
from notification_delivery where channel='INBOX';
