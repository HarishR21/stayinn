ALTER TABLE booked_stay
    ADD COLUMN checked_out_at timestamptz,
    ADD COLUMN used_until date CHECK (used_until BETWEEN arrival AND departure),
    ADD COLUMN checkout_refund numeric(20,2) CHECK (checkout_refund BETWEEN 0 AND total);
CREATE TABLE checkout_preview (
    id uuid PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES booked_stay,
    actor_id uuid NOT NULL REFERENCES account,
    version integer NOT NULL,
    used_until date NOT NULL,
    expires_at timestamptz NOT NULL,
    settlement jsonb NOT NULL
);
CREATE INDEX departure_previews ON checkout_preview(booking_id);
CREATE TABLE desk_refund (
    booking_id uuid PRIMARY KEY REFERENCES desk_receipt(booking_id),
    method text NOT NULL CHECK(method IN ('CASH','UPI','CARD')),
    amount numeric(20,2) NOT NULL CHECK(amount>0),
    reference varchar(80),
    actor_id uuid NOT NULL REFERENCES account,
    paid_at timestamptz NOT NULL
);
-- A late-in-the-day departure can still consume tonight's inventory.
ALTER TABLE room_commitment ADD COLUMN retained_until timestamptz;
CREATE INDEX pending_retained_rooms ON room_commitment(type_id,retained_until)
    WHERE retained_until IS NOT NULL AND released_at IS NULL;
