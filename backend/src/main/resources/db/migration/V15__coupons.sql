CREATE TABLE coupon (
    id uuid PRIMARY KEY,
    code varchar(32) NOT NULL UNIQUE CHECK (code ~ '^[A-Z0-9_-]{3,32}$'),
    kind text NOT NULL CHECK (kind IN ('FLAT','PERCENT')),
    amount numeric(15,2) NOT NULL CHECK (amount > 0),
    cap numeric(15,2) CHECK (cap > 0),
    minimum numeric(15,2) CHECK (minimum >= 0),
    nights integer CHECK (nights BETWEEN 1 AND 30),
    starts_at timestamptz,
    ends_at timestamptz,
    total_limit integer CHECK (total_limit > 0),
    guest_limit integer CHECK (guest_limit > 0),
    active boolean NOT NULL DEFAULT false,
    version integer NOT NULL DEFAULT 1,
    CHECK ((kind='FLAT' AND cap IS NULL) OR (kind='PERCENT' AND amount <= 100 AND cap IS NOT NULL)),
    CHECK (starts_at < ends_at),
    CHECK (guest_limit <= total_limit)
);

-- Keep released rows for the first-use edit restriction. Booking FK follows with booking creation.
CREATE TABLE coupon_use (
    booking_id uuid PRIMARY KEY,
    coupon_id uuid NOT NULL REFERENCES coupon,
    guest_id uuid NOT NULL REFERENCES account,
    state text NOT NULL CHECK (state IN ('RESERVED','CONSUMED','RELEASED')),
    expires_at timestamptz,
    CHECK (state <> 'RESERVED' OR expires_at IS NOT NULL)
);
CREATE INDEX coupon_usage ON coupon_use(coupon_id,guest_id,state);

CREATE TABLE coupon_audit (
    coupon_id uuid NOT NULL REFERENCES coupon,
    version integer NOT NULL,
    actor_id uuid NOT NULL REFERENCES account,
    occurred_at timestamptz NOT NULL,
    action text NOT NULL,
    terms jsonb NOT NULL,
    PRIMARY KEY(coupon_id,version)
);
