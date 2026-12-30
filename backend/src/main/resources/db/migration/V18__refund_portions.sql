-- A top-up belongs to a later stay revision. Keep the original collection unique.
ALTER TABLE payment_receipt
    ADD COLUMN stay_version integer NOT NULL DEFAULT 1 CHECK (stay_version>0),
    ADD COLUMN committed numeric(20,2) NOT NULL DEFAULT 0 CHECK (committed BETWEEN 0 AND amount);
DROP INDEX original_collection;
CREATE UNIQUE INDEX applied_collection ON payment_receipt(booking_id,stay_version) WHERE applied;

ALTER TABLE payment_refund DROP CONSTRAINT payment_refund_payment_id_key,
    ADD COLUMN stay_version integer NOT NULL DEFAULT 1 CHECK (stay_version>0),
    ADD UNIQUE (payment_id,stay_version,reason);
UPDATE payment_receipt p SET committed=r.amount FROM payment_refund r WHERE p.payment_id=r.payment_id;

-- A failed delivery still owes the guest that amount. Status changes never free it.
CREATE FUNCTION reserve_refund_portion() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP='UPDATE' THEN
        IF (OLD.payment_id,OLD.amount,OLD.reason,OLD.stay_version,OLD.id) IS DISTINCT FROM
           (NEW.payment_id,NEW.amount,NEW.reason,NEW.stay_version,NEW.id) THEN
            RAISE EXCEPTION 'Refund obligation cannot be reassigned or resized';
        END IF;
    ELSE
        UPDATE payment_receipt SET committed=committed+NEW.amount WHERE payment_id=NEW.payment_id;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER reserve_portion AFTER INSERT OR UPDATE ON payment_refund
FOR EACH ROW EXECUTE FUNCTION reserve_refund_portion();

-- Existing unaccepted previews must be refreshed. Accepted tokens remain replayable.
ALTER TABLE cancellation_preview ADD COLUMN settlement jsonb;
ALTER TABLE booked_stay ADD COLUMN retained_charge numeric(20,2) CHECK (retained_charge>=0);
UPDATE booked_stay s SET retained_charge=CASE
    WHEN state='NO_SHOW' THEN first_total
    WHEN state='EXPIRED' THEN 0
    ELSE (SELECT retained FROM cancellation_preview WHERE booking_id=s.booking_id AND accepted_at IS NOT NULL LIMIT 1)
END WHERE state IN ('NO_SHOW','EXPIRED','CANCELLED');
