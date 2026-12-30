CREATE TABLE stay_move (
    id uuid PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES booked_stay,
    version integer NOT NULL,
    arrival date NOT NULL,
    departure date NOT NULL CHECK (departure>arrival),
    original jsonb NOT NULL,
    plan jsonb NOT NULL,
    status text NOT NULL CHECK(status IN ('PREVIEW','HELD','APPLIED','EXPIRED','ABANDONED','FAILED','CANCELLED')),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    finished_at timestamptz,
    UNIQUE(id,booking_id)
);
CREATE UNIQUE INDEX active_move ON stay_move(booking_id) WHERE status IN ('HELD','APPLIED');
CREATE INDEX due_moves ON stay_move(expires_at) WHERE status IN ('HELD','PREVIEW');
ALTER TABLE payment_attempt ADD COLUMN move_id uuid,
    ADD FOREIGN KEY(move_id,booking_id) REFERENCES stay_move(id,booking_id);
ALTER TABLE room_commitment ADD COLUMN move_id uuid,
    ADD FOREIGN KEY(move_id,booking_id) REFERENCES stay_move(id,booking_id);
CREATE INDEX move_rooms ON room_commitment(move_id) WHERE move_id IS NOT NULL;
