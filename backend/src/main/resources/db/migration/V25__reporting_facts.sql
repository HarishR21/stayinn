CREATE INDEX confirmed_booking_history ON booking_history(booking_id) WHERE next_state='CONFIRMED';
CREATE INDEX inventory_by_day ON nightly_inventory(stay_date,type_id) INCLUDE (total,blocked);

-- Use the final accepted quote, never current prices or the payment attempt count.
CREATE VIEW report_night AS
SELECT s.booking_id,s.hotel_id,s.arrival,s.departure,s.zone,s.state,s.checked_in_at,
       s.checked_out_at,s.used_until,s.checkout_refund,s.no_show_at,s.commission_rate,s.retained_net,
       q.date AS stay_date,q.subtotal,q.discount,q.net,q.gst
FROM booked_stay s
CROSS JOIN LATERAL jsonb_array_elements(s.quote->'rooms') room
CROSS JOIN LATERAL jsonb_to_recordset(room->'nights')
    AS q(date date, subtotal numeric, discount numeric, net numeric, gst numeric)
WHERE s.state IN ('CHECKED_IN','CHECKED_OUT','CANCELLED','NO_SHOW');
