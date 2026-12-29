CREATE TABLE hotel (
    id uuid PRIMARY KEY,
    owner_id uuid NOT NULL REFERENCES partner_profile(account_id),
    create_key uuid NOT NULL,
    city_id uuid NOT NULL REFERENCES city,
    name varchar(150) NOT NULL,
    zone text NOT NULL,
    profile jsonb NOT NULL,
    status text NOT NULL CHECK (status IN ('PENDING_APPROVAL','REJECTED','APPROVED','SUSPENDED')),
    version bigint NOT NULL DEFAULT 0,
    commission numeric(5,2) NOT NULL DEFAULT 15 CHECK (commission BETWEEN 0 AND 100),
    submitted_at timestamptz NOT NULL,
    UNIQUE(owner_id,create_key)
);
CREATE INDEX hotel_city_status ON hotel(city_id,status);
CREATE INDEX hotel_queue ON hotel(status,submitted_at,id);
CREATE TABLE hotel_history (
    hotel_id uuid NOT NULL REFERENCES hotel,
    version bigint NOT NULL,
    actor_id uuid NOT NULL REFERENCES account,
    actor_type text NOT NULL,
    occurred_at timestamptz NOT NULL,
    action text NOT NULL,
    from_status text,
    to_status text NOT NULL,
    reason varchar(500),
    snapshot jsonb NOT NULL,
    PRIMARY KEY(hotel_id,version)
);
CREATE TABLE room_type (
    id uuid PRIMARY KEY,
    hotel_id uuid NOT NULL REFERENCES hotel,
    name text NOT NULL,
    description text NOT NULL,
    base_price numeric(15,2) NOT NULL CHECK(base_price>0),
    max_occupancy int NOT NULL CHECK(max_occupancy>0),
    max_adults int NOT NULL CHECK(max_adults BETWEEN 0 AND max_occupancy),
    max_children int NOT NULL CHECK(max_children BETWEEN 0 AND max_occupancy),
    active boolean NOT NULL DEFAULT true,
    UNIQUE(hotel_id,id)
);
CREATE UNIQUE INDEX hotel_type_name ON room_type(hotel_id,lower(name));
CREATE TABLE physical_room (
    id uuid PRIMARY KEY,
    hotel_id uuid NOT NULL,
    type_id uuid NOT NULL,
    number text NOT NULL,
    floor text,
    active boolean NOT NULL DEFAULT true,
    FOREIGN KEY(hotel_id,type_id) REFERENCES room_type(hotel_id,id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX hotel_room_number ON physical_room(hotel_id,lower(number));
CREATE INDEX rooms_by_type ON physical_room(type_id,active);
CREATE TABLE hotel_amenity (
    hotel_id uuid REFERENCES hotel,
    amenity_id uuid REFERENCES amenity,
    PRIMARY KEY(hotel_id,amenity_id)
);
CREATE TABLE room_type_amenity (
    type_id uuid REFERENCES room_type ON DELETE CASCADE,
    amenity_id uuid REFERENCES amenity,
    PRIMARY KEY(type_id,amenity_id)
);
CREATE TABLE nightly_inventory (
    type_id uuid REFERENCES room_type ON DELETE CASCADE,
    stay_date date NOT NULL,
    total int NOT NULL CHECK(total>=0),
    blocked int NOT NULL DEFAULT 0 CHECK(blocked>=0),
    held int NOT NULL DEFAULT 0 CHECK(held>=0),
    sold int NOT NULL DEFAULT 0 CHECK(sold>=0),
    CHECK(blocked+held+sold<=total),
    PRIMARY KEY(type_id,stay_date)
);
CREATE TABLE property_image (
    id uuid PRIMARY KEY,
    hotel_id uuid NOT NULL REFERENCES hotel,
    type_id uuid,
    position int NOT NULL CHECK(position>=0),
    media_type text NOT NULL,
    object_key text NOT NULL,
    FOREIGN KEY(hotel_id,type_id) REFERENCES room_type(hotel_id,id) ON DELETE CASCADE,
    UNIQUE NULLS NOT DISTINCT(hotel_id,type_id,position)
);
CREATE TABLE staged_image (
    object_key text PRIMARY KEY,
    expires_at timestamptz NOT NULL
);
