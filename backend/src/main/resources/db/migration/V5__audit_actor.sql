-- account_id identifies the target. Leave historical actors unknown.
ALTER TABLE auth_audit ADD COLUMN actor_id uuid REFERENCES account;
