-- Existing verified accounts keep their timestamp. Registration still supplies it.
ALTER TABLE account ALTER COLUMN verified_at DROP NOT NULL;

CREATE TABLE login_challenge (
    id uuid PRIMARY KEY,
    email text NOT NULL UNIQUE,
    account_id uuid REFERENCES account,
    code_hash bytea NOT NULL,
    expires_at timestamptz NOT NULL,
    failures smallint NOT NULL DEFAULT 0 CHECK (failures BETWEEN 0 AND 5)
);
CREATE INDEX login_challenge_expiry ON login_challenge (expires_at);
