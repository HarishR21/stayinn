ALTER TABLE booked_stay DROP CONSTRAINT booked_stay_method_check,
    ADD CHECK (method IN ('PAY_AT_HOTEL','ZERO_DUE','ONLINE')),
    ADD CHECK (state <> 'PENDING_PAYMENT' OR (method='ONLINE' AND expires_at IS NOT NULL));
CREATE INDEX overdue_holds ON booked_stay(expires_at) WHERE state='PENDING_PAYMENT';

CREATE TABLE payment_attempt (
    id uuid PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES booking,
    order_id text UNIQUE,
    amount numeric(20,2) NOT NULL CHECK(amount>=1),
    status text NOT NULL CHECK(status IN ('STARTING','OPEN','FAILED','CAPTURED')),
    failure text,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);
CREATE INDEX booking_attempts ON payment_attempt(booking_id);
CREATE TABLE payment_receipt (
    payment_id text PRIMARY KEY,
    attempt_id uuid NOT NULL REFERENCES payment_attempt,
    booking_id uuid NOT NULL REFERENCES booking,
    amount numeric(20,2) NOT NULL CHECK(amount>0),
    applied boolean NOT NULL,
    received_at timestamptz NOT NULL
);
CREATE UNIQUE INDEX original_collection ON payment_receipt(booking_id) WHERE applied;
CREATE TABLE payment_refund (
    id uuid PRIMARY KEY,
    payment_id text UNIQUE NOT NULL REFERENCES payment_receipt,
    provider_id text UNIQUE,
    amount numeric(20,2) NOT NULL CHECK(amount>0),
    reason text NOT NULL,
    status text NOT NULL CHECK(status IN ('REQUESTED','SUBMITTING','PENDING','PROCESSED','FAILED')),
    failure text,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);
CREATE TABLE payment_history (
    sequence bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind text NOT NULL,
    entity_id uuid NOT NULL,
    status text NOT NULL,
    failure text,
    occurred_at timestamptz NOT NULL
);
CREATE FUNCTION record_payment_state() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP='INSERT' OR OLD.status IS DISTINCT FROM NEW.status THEN
        INSERT INTO payment_history(kind,entity_id,status,failure,occurred_at)
        VALUES(TG_TABLE_NAME,NEW.id,NEW.status,NEW.failure,NEW.updated_at);
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER attempt_history AFTER INSERT OR UPDATE ON payment_attempt
FOR EACH ROW EXECUTE FUNCTION record_payment_state();
CREATE TRIGGER refund_history AFTER INSERT OR UPDATE ON payment_refund
FOR EACH ROW EXECUTE FUNCTION record_payment_state();
