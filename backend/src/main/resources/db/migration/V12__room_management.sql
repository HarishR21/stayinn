-- One schedule per reserved room. The booking workflow will own its lifecycle.
CREATE TABLE room_commitment (
    id uuid PRIMARY KEY,
    type_id uuid NOT NULL REFERENCES room_type,
    room_id uuid NOT NULL REFERENCES physical_room,
    arrival date NOT NULL,
    departure date NOT NULL CHECK(departure > arrival),
    adults int NOT NULL CHECK(adults >= 0),
    children int NOT NULL CHECK(children >= 0),
    fixed boolean NOT NULL DEFAULT false,
    hold_until timestamptz,
    released_at timestamptz,
    snapshot jsonb NOT NULL,
    CHECK(NOT fixed OR hold_until IS NULL)
);
CREATE INDEX outstanding_rooms ON room_commitment(type_id,arrival) WHERE released_at IS NULL;

CREATE TABLE room_block (
    id uuid PRIMARY KEY,
    room_id uuid NOT NULL REFERENCES physical_room,
    starts date NOT NULL,
    ends date NOT NULL CHECK(ends > starts),
    reason text NOT NULL,
    actor_id uuid NOT NULL REFERENCES account,
    created_at timestamptz NOT NULL,
    released_at timestamptz
);
CREATE INDEX outstanding_blocks ON room_block(room_id,starts) WHERE released_at IS NULL;

CREATE TABLE inventory_history (
    hotel_id uuid NOT NULL,
    version bigint NOT NULL,
    target_id uuid NOT NULL,
    action text NOT NULL,
    snapshot jsonb NOT NULL,
    PRIMARY KEY(hotel_id,version),
    FOREIGN KEY(hotel_id,version) REFERENCES hotel_history(hotel_id,version)
);
