ALTER TABLE hotel ADD COLUMN commission_version integer NOT NULL DEFAULT 0 CHECK (commission_version >= 0);

CREATE TABLE commission_history (
    hotel_id uuid NOT NULL REFERENCES hotel,
    version integer NOT NULL CHECK (version > 0),
    actor_id uuid NOT NULL REFERENCES account,
    occurred_at timestamptz NOT NULL,
    previous_rate numeric(5,2) NOT NULL CHECK (previous_rate BETWEEN 0 AND 100),
    new_rate numeric(5,2) NOT NULL CHECK (new_rate BETWEEN 0 AND 100),
    PRIMARY KEY(hotel_id, version),
    CHECK (previous_rate <> new_rate)
);
