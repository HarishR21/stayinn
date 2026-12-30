CREATE TABLE city (
    id uuid PRIMARY KEY,
    name varchar(100) NOT NULL CHECK (btrim(name) <> ''),
    state text NOT NULL CHECK (btrim(state) <> ''),
    country text NOT NULL DEFAULT 'India' CHECK (country = 'India'),
    active boolean NOT NULL DEFAULT true,
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);
CREATE UNIQUE INDEX city_destination ON city(lower(name),lower(state));

CREATE TABLE amenity (
    id uuid PRIMARY KEY,
    name varchar(100) NOT NULL CHECK (btrim(name) <> ''),
    scope text NOT NULL CHECK (scope IN ('HOTEL','ROOM_TYPE','BOTH')),
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);
CREATE UNIQUE INDEX amenity_definition ON amenity(lower(name));

CREATE TABLE catalog_audit (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id uuid NOT NULL REFERENCES account,
    target_id uuid NOT NULL,
    action text NOT NULL,
    occurred_at timestamptz NOT NULL,
    version bigint NOT NULL,
    name text NOT NULL,
    state text,
    scope text,
    active boolean,
    UNIQUE(target_id,version)
);
