CREATE TABLE notification_event (
    id uuid PRIMARY KEY,
    event_type text NOT NULL,
    target_id uuid NOT NULL,
    occurred_at timestamptz NOT NULL,
    subject text NOT NULL,
    body text NOT NULL
);

CREATE TABLE notification_delivery (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES notification_event,
    recipient uuid NOT NULL REFERENCES account,
    channel text NOT NULL CHECK (channel IN ('INBOX','EMAIL')),
    due_at timestamptz NOT NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 4),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','SENT','FAILED')),
    last_error text,
    UNIQUE(event_id,recipient,channel)
);
CREATE INDEX notification_due ON notification_delivery(due_at,id) WHERE status='PENDING';

CREATE TABLE inbox_message (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL REFERENCES notification_event,
    recipient uuid NOT NULL REFERENCES account,
    delivered_at timestamptz NOT NULL,
    read_at timestamptz,
    UNIQUE(event_id,recipient)
);
CREATE INDEX inbox_recipient ON inbox_message(recipient,delivered_at);
