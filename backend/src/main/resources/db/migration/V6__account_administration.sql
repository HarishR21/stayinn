CREATE TABLE admin_invitation (
    id uuid PRIMARY KEY,
    email text NOT NULL UNIQUE CHECK (email = lower(btrim(email))),
    full_name text NOT NULL,
    invited_by uuid NOT NULL REFERENCES account,
    token_hash bytea NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX admin_invitation_expiry ON admin_invitation (expires_at);

-- Retain the invitation reference after the one-time credential is removed.
ALTER TABLE auth_audit ADD COLUMN invitation_id uuid,
    ADD COLUMN reason varchar(500),
    ADD COLUMN from_status text,
    ADD COLUMN to_status text;
CREATE INDEX account_directory ON account (lower(full_name), id) WHERE role IN ('GUEST','PARTNER');
