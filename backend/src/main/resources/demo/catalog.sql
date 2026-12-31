-- Session-local helpers disappear when this connection closes.
create or replace function pg_temp.sid(label text) returns uuid language sql immutable
as $$ select md5('stayinn-demo-'||label)::uuid $$;

insert into account(id,email,full_name,mobile,password_hash,role,status,verified_at)
select pg_temp.sid('user'||n),
 (case when n=0 then 'admin' when n<0 then 'partner'||abs(n) else 'guest'||n end)||'@stayinn.example',
 case n when 0 then 'Ananya Rao' when -1 then 'Arjun Menon' when -2 then 'Kavya Iyer' else
 (array['Meera','Dev','Aditya','Nisha','Kiran','Asha','Rahul','Ishita','Suraj','Vidya','Pranav','Deepa','Neel','Rohan','Sneha'])[1+(n-1)%15]
 ||' '||(array['Rao','Pillai','Kapoor','Nair','Patel','Das','Shah','Reddy','Kumar','Singh','Bhat'])[1+((n-1)/15)%11] end,
 '+91'||(9000001000+n),hash,case when n=0 then 'ADMIN' when n<0 then 'PARTNER' else 'GUEST' end,
 'ACTIVE',now()-interval '1 year' from credentials;

insert into partner_profile
select id,gen_random_uuid(),case when full_name='Arjun Menon' then 'Cedar Hospitality' else 'Southern Trails Hotels' end,
 now()-interval '11 months','APPROVED',null from account where role='PARTNER';
insert into partner_application_history(account_id,application_id,actor_id,occurred_at,full_name,mobile,business_name,review_status)
select a.id,p.application_id,case when i=0 then a.id else pg_temp.sid('user0') end,
 submitted_at+i*interval '1 day',full_name,mobile,business_name,case when i=0 then 'PENDING_APPROVAL' else 'APPROVED' end
from partner_profile p join account a on a.id=p.account_id cross join generate_series(0,1) i;

insert into city(id,name,state,created_at,updated_at)
select pg_temp.sid('city'||n),name,case when n=3 then 'Karnataka' else 'Tamil Nadu' end,
 now()-interval '10 months',now()-interval '10 months'
from unnest(array['Chennai','Coimbatore','Bengaluru']) with ordinality c(name,n);
insert into amenity(id,name,scope,created_at,updated_at)
select pg_temp.sid('amenity'||n),name,case when n<=12 then 'HOTEL' else 'ROOM_TYPE' end,
 now()-interval '10 months',now()-interval '10 months'
from unnest(array['Wi-Fi','Parking','Restaurant','Pool','Fitness centre','Airport transfer','Meeting rooms','Lift',
 'Laundry','Accessible entrance','Breakfast','Garden','Air conditioning','Television','Work desk','Balcony',
 'Mini fridge','Tea and coffee','Bathtub','Room service','Safe','Premium bedding','Reading lights','Hair dryer'])
 with ordinality a(name,n);

create temp table properties on commit drop as
select i::int,pg_temp.sid('hotel'||i) id,pg_temp.sid('city'||(1+(i-1)%12/4)) city_id,name,
 (array['Marina Road','Cathedral Road','Adyar Main Road','Harbour Road','Race Course Road','Avinashi Road',
 'Siruvani Road','Cross Cut Road','MG Road','Whitefield Main Road','100 Feet Road','Kasturba Road',
 'Anna Salai','Trichy Road','Church Street'])[i] street,
 (array['600005','600086','600020','600001','641018','641004','641101','641012','560001','560066','560038','560001','600002','641018','560001'])[i] pin
from unnest(array['Marina Crest','Coromandel Grand','Adyar Grove','Harbour View Residency','Western Ghats Retreat',
 'Kovai Central','Siruvani Heights','Cotton City Inn','Garden City Grand','Whitefield Suites','Indiranagar House',
 'Cubbon Park Residency','Lotus Court','Coconut Grove','Ashoka House']) with ordinality h(name,i);

insert into hotel(id,owner_id,create_key,city_id,name,zone,profile,status,version,commission,submitted_at,commission_version)
select id,pg_temp.sid('user-'||(2-i%2)),gen_random_uuid(),city_id,name,'Asia/Kolkata','{}',
 case i when 13 then 'PENDING_APPROVAL' when 14 then 'REJECTED' when 15 then 'SUSPENDED' else 'APPROVED' end,
 case i when 13 then 0 when 15 then 2 else 1 end,(array[15,12,17.5,20])[1+i%4],
 now()-interval '9 months',case when i%4=0 then 0 else 1 end from properties;
insert into commission_history
select id,1,pg_temp.sid('user0'),submitted_at+interval '3 days',15,commission from hotel where commission<>15;
insert into hotel_amenity
select id,pg_temp.sid('amenity'||a) from properties cross join generate_series(1,12) a where a<=3 or (i+a)%3<>0;
insert into room_type(id,hotel_id,name,description,base_price,max_occupancy,max_adults,max_children,rate_version)
select pg_temp.sid('type'||i||'-'||t),id,(array['Standard','Deluxe','Suite'])[t],
 (array['A quiet double room with a reading corner','A spacious room with a lounge area','Separate living and sleeping areas for families'])[t],
 (array[1499,2999,5999])[t]+((i*7)%10)*t*200,2+t,1+t,case when t=1 then 1 else 2 end,1
from properties cross join generate_series(1,3)t;
insert into room_type_amenity
select r.id,pg_temp.sid('amenity'||a) from room_type r join properties p on p.id=r.hotel_id
cross join generate_series(13,24)a where a<=15 or (a+p.i)%4<r.max_adults-1;
insert into physical_room(id,hotel_id,type_id,number,floor)
select pg_temp.sid(r.id::text||'-'||n),hotel_id,id,((max_adults-1)*100+n)::text,(max_adults-1)::text
from room_type r cross join lateral generate_series(1,(5-max_adults)*4)n;

insert into property_image
select pg_temp.sid('cover'||i),id,null,0,'image/jpeg','demo/'||i||'/hotel/'||(1+(i-1)%13) from properties
union all
select pg_temp.sid('photo'||r.id),p.id,r.id,0,case when i=1 and max_adults=2 then 'image/png' else 'image/jpeg' end,
 'demo/'||i||'/room/'||max_adults||'/'||case when i=1 and max_adults=2 then 'fixture' else (1+((i-1)*3+max_adults-2)%10)::text end
from properties p join room_type r on r.hotel_id=p.id;

update hotel h set profile=jsonb_build_object('name',h.name,'cityId',c.id,'zone',h.zone,
 'description',h.name||' is on '||p.street||' in '||c.name||'. '||
 (array['Enjoy a quiet base for a weekend away.','Settle in for a business trip with space to work.',
 'Bring the family and spread out in a suite.','Walk to local cafes and explore the neighbourhood.'])[1+p.i%4],
 'address',(10+p.i)||' '||p.street||', '||c.name,'pin',p.pin,'phone',(9000002000+p.i)::text,
 'email','desk'||p.i||'@stayinn.example','images',jsonb_build_array(pg_temp.sid('cover'||p.i)),
 'amenities',(select jsonb_agg(amenity_id) from hotel_amenity where hotel_id=h.id),
 'types',(select jsonb_agg(jsonb_build_object('name',r.name,'description',r.description,'price',r.base_price::text,
 'occupancy',max_occupancy,'adults',max_adults,'children',max_children,'images',jsonb_build_array(pg_temp.sid('photo'||r.id)),
 'amenities',(select jsonb_agg(amenity_id) from room_type_amenity where type_id=r.id),
 'rooms',(select jsonb_agg(jsonb_build_object('number',number,'floor',floor) order by number) from physical_room where type_id=r.id))
 order by base_price) from room_type r where r.hotel_id=h.id))
from properties p join city c on c.id=p.city_id where h.id=p.id;
insert into hotel_history
select id,v,case when v=0 then owner_id else pg_temp.sid('user0') end,case when v=0 then 'PARTNER' else 'ADMIN' end,
 submitted_at+v*interval '1 day',case when v=0 then 'HOTEL_SUBMITTED' else 'HOTEL_'||s end,
 case v when 1 then 'PENDING_APPROVAL' when 2 then 'APPROVED' end,s,
 case s when 'REJECTED' then 'Please verify the address.' when 'SUSPENDED' then 'Property undergoing renovation.' end,profile
from hotel cross join lateral generate_series(0,version)v
cross join lateral (select case when v=0 then 'PENDING_APPROVAL' when v=1 and status='SUSPENDED' then 'APPROVED' else status end s) states;

insert into price_override
select id,current_date+d,base_price+500 from room_type cross join unnest(array[-21,-20,5,6,14])d;
insert into price_override_history
select t.id,1,o.stay_date,h.owner_id,h.submitted_at+interval '10 days',t.base_price,null,o.price
from price_override o join room_type t on t.id=o.type_id join hotel h on h.id=t.hotel_id;
insert into room_block(id,room_id,starts,ends,reason,actor_id,created_at)
select gen_random_uuid(),r.id,current_date+d,current_date+d+2,
 case d when 0 then 'Air conditioning repair' when 8 then 'Plumbing inspection' else 'Repainting' end,
 h.owner_id,now()-interval '5 months'
from physical_room r join hotel h on h.id=r.hotel_id join sellable_hotel s on s.id=h.id
cross join unnest(array[-15,0,8,22])d where r.number='112';

insert into coupon
select pg_temp.sid(code),code,kind,amount,cap,minimum,nights,now()-interval '6 months',now()+interval '6 months',2000,100,true,1
from (values ('WELCOME10','PERCENT',10,750,0,1),('STAY500','FLAT',500,null,1500,1),
 ('LONGSTAY15','PERCENT',15,2000,0,3)) c(code,kind,amount,cap,minimum,nights);
insert into coupon_audit
select id,1,pg_temp.sid('user0'),starts_at,'CREATED',jsonb_build_object('kind',kind,'amount',amount::text,
 'cap',cap::text,'minimum',minimum::text,'nights',nights,'startsAt',starts_at,'endsAt',ends_at,
 'totalLimit',total_limit,'guestLimit',guest_limit) from coupon;
