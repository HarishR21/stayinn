ALTER TABLE account ADD COLUMN credential_version bigint NOT NULL DEFAULT 0;

CREATE TABLE password_reset (
    account_id uuid PRIMARY KEY REFERENCES account,
    token_hash bytea NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX password_reset_expiry ON password_reset (expires_at);
