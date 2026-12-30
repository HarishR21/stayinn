ALTER TABLE booked_stay ADD COLUMN checked_in_at timestamptz;
ALTER TABLE room_commitment ADD COLUMN assigned_number text;
CREATE TABLE desk_receipt (
    id uuid PRIMARY KEY,
    booking_id uuid UNIQUE NOT NULL REFERENCES booked_stay,
    amount numeric(20,2) NOT NULL CHECK (amount>0),
    method text NOT NULL CHECK(method IN ('CASH','UPI','CARD')),
    reference varchar(80),
    actor_id uuid NOT NULL REFERENCES account,
    received_at timestamptz NOT NULL
);
CREATE INDEX desk_balances ON booked_stay(hotel_id) WHERE due>0;
CREATE INDEX occupied_stays ON booked_stay(hotel_id,departure) WHERE state='CHECKED_IN';
