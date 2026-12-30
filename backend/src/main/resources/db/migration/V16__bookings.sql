CREATE TABLE booking (
    id uuid PRIMARY KEY,
    guest_id uuid NOT NULL REFERENCES account,
    reference text NOT NULL UNIQUE,
    creation_key uuid NOT NULL,
    request_body text NOT NULL,
    UNIQUE(guest_id,creation_key),
    UNIQUE(id,guest_id)
);
ALTER TABLE coupon_use ADD FOREIGN KEY(booking_id,guest_id) REFERENCES booking(id,guest_id);
ALTER TABLE room_commitment ADD COLUMN booking_id uuid REFERENCES booking;
CREATE INDEX booking_rooms ON room_commitment(booking_id);

CREATE TABLE booked_stay (
    booking_id uuid PRIMARY KEY REFERENCES booking,
    hotel_id uuid NOT NULL REFERENCES hotel,
    arrival date NOT NULL,
    departure date NOT NULL CHECK (departure-arrival BETWEEN 1 AND 30),
    zone text NOT NULL,
    hotel_name text NOT NULL,
    created_at timestamptz NOT NULL,
    no_show_at timestamptz NOT NULL,
    expires_at timestamptz,
    state text NOT NULL CHECK (state IN ('PENDING_PAYMENT','CONFIRMED','CHECKED_IN','CHECKED_OUT','EXPIRED','CANCELLED','NO_SHOW')),
    version integer NOT NULL DEFAULT 1,
    method text NOT NULL CHECK (method IN ('PAY_AT_HOTEL','ZERO_DUE')),
    quote jsonb NOT NULL,
    coupon_terms jsonb,
    email text NOT NULL,
    total numeric(20,2) NOT NULL CHECK(total>=0),
    first_total numeric(20,2) NOT NULL,
    first_net numeric(20,2) NOT NULL,
    retained_net numeric(20,2) NOT NULL,
    commission_rate numeric(5,2) NOT NULL,
    commission numeric(20,2) NOT NULL,
    payout numeric(20,2) NOT NULL,
    due numeric(20,2) NOT NULL CHECK(due>=0)
);
CREATE INDEX hotel_stays ON booked_stay(hotel_id,arrival,departure);
CREATE INDEX overdue_stays ON booked_stay(no_show_at) WHERE state='CONFIRMED';
CREATE TABLE booking_history (
    booking_id uuid NOT NULL REFERENCES booking,
    version integer NOT NULL,
    occurred_at timestamptz NOT NULL,
    actor_type text NOT NULL,
    actor_id uuid REFERENCES account,
    previous_state text,
    next_state text NOT NULL,
    trigger_name text NOT NULL,
    PRIMARY KEY(booking_id,version)
);
CREATE TABLE booking_payment (
    booking_id uuid PRIMARY KEY REFERENCES booking,
    outcome text NOT NULL,
    amount numeric(20,2) NOT NULL,
    occurred_at timestamptz NOT NULL
);
CREATE TABLE cancellation_preview (
    id uuid PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES booking,
    version integer NOT NULL,
    expires_at timestamptz NOT NULL,
    retained numeric(20,2) NOT NULL,
    due numeric(20,2) NOT NULL,
    accepted_at timestamptz
);
CREATE INDEX booking_previews ON cancellation_preview(booking_id);
