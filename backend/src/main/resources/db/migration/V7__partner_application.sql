ALTER TABLE registration ADD COLUMN business_name varchar(150)
    CHECK (business_name IS NULL OR length(btrim(business_name)) > 0);

CREATE TABLE partner_profile (
    account_id uuid PRIMARY KEY REFERENCES account,
    application_id uuid NOT NULL UNIQUE,
    business_name varchar(150) NOT NULL CHECK (length(btrim(business_name)) > 0),
    submitted_at timestamptz NOT NULL,
    review_status text NOT NULL DEFAULT 'PENDING_APPROVAL'
        CHECK (review_status IN ('PENDING_APPROVAL','REJECTED','APPROVED')),
    rejection_reason varchar(500),
    CHECK ((review_status='REJECTED') = (rejection_reason IS NOT NULL))
);
CREATE INDEX partner_queue ON partner_profile(review_status,submitted_at,application_id);

-- A new application ID on each correction makes a previous review link stale.
CREATE TABLE partner_application_history (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id uuid NOT NULL REFERENCES partner_profile,
    application_id uuid NOT NULL,
    actor_id uuid NOT NULL REFERENCES account,
    occurred_at timestamptz NOT NULL,
    full_name text NOT NULL,
    mobile text NOT NULL,
    business_name varchar(150) NOT NULL,
    review_status text NOT NULL CHECK (review_status IN ('PENDING_APPROVAL','REJECTED','APPROVED')),
    rejection_reason varchar(500),
    UNIQUE(application_id,review_status)
);
CREATE INDEX partner_history ON partner_application_history(account_id,id);
