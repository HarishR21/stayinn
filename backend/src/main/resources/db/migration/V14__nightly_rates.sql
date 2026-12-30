ALTER TABLE room_type ADD COLUMN rate_version bigint NOT NULL DEFAULT 0;

CREATE TABLE price_override (
    type_id uuid NOT NULL REFERENCES room_type,
    stay_date date NOT NULL,
    price numeric(15,2) NOT NULL CHECK (price > 0),
    PRIMARY KEY (type_id,stay_date)
);

-- A revision groups the changed nights of a single range edit. A null price means base.
CREATE TABLE price_override_history (
    type_id uuid NOT NULL REFERENCES room_type,
    revision bigint NOT NULL,
    stay_date date NOT NULL,
    actor_id uuid NOT NULL REFERENCES account,
    occurred_at timestamptz NOT NULL,
    base_price numeric(15,2) NOT NULL CHECK (base_price > 0),
    previous_price numeric(15,2) CHECK (previous_price > 0),
    next_price numeric(15,2) CHECK (next_price > 0),
    PRIMARY KEY (type_id,revision,stay_date),
    CHECK (previous_price IS DISTINCT FROM next_price)
);
