-- NULL means that the provider reconfirmed failure after the grace period.
ALTER TABLE payment_attempt ADD COLUMN next_poll_at timestamptz DEFAULT '-infinity';
CREATE INDEX payment_poll_queue ON payment_attempt(next_poll_at,id)
    WHERE order_id IS NOT NULL AND status IN ('OPEN','FAILED') AND next_poll_at IS NOT NULL;
