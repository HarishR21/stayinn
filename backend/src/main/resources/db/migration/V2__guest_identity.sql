CREATE TABLE account (
    id uuid PRIMARY KEY,
    email text NOT NULL UNIQUE CHECK (email = lower(btrim(email))),
    full_name text NOT NULL,
    mobile text NOT NULL CHECK (mobile ~ '^[+]91[0-9]{10}$'),
    password_hash text NOT NULL,
    role text NOT NULL CHECK (role IN ('GUEST','PARTNER','ADMIN')),
    status text NOT NULL CHECK (status IN ('ACTIVE','PENDING_APPROVAL','REJECTED','DEACTIVATED')),
    verified_at timestamptz NOT NULL
);

CREATE TABLE registration (
    id uuid PRIMARY KEY,
    email text NOT NULL UNIQUE,
    full_name text NOT NULL,
    mobile text NOT NULL,
    password_hash text NOT NULL,
    expires_at timestamptz NOT NULL,
    code_hash bytea,
    code_until timestamptz NOT NULL,
    failures integer NOT NULL DEFAULT 0 CHECK (failures BETWEEN 0 AND 5)
);

CREATE TABLE auth_attempt (
    subject text NOT NULL,
    action text NOT NULL,
    occurred_at timestamptz NOT NULL
);
CREATE INDEX auth_attempt_window ON auth_attempt (subject, action, occurred_at);

CREATE TABLE auth_audit (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at timestamptz NOT NULL,
    actor_type text NOT NULL,
    account_id uuid REFERENCES account,
    action text NOT NULL,
    outcome text NOT NULL
);
