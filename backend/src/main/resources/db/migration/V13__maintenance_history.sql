-- Keep the original interval intact when an owner releases it early.
ALTER TABLE room_block
    ADD COLUMN released_by uuid REFERENCES account,
    ADD COLUMN release_from date,
    ADD CONSTRAINT block_release_details CHECK (
        (released_at IS NULL AND released_by IS NULL AND release_from IS NULL) OR
        (released_at IS NOT NULL AND released_by IS NOT NULL AND release_from IS NOT NULL
            AND release_from >= starts AND release_from < ends)
    ) NOT VALID;
CREATE INDEX room_block_history ON room_block(room_id,starts DESC,id);

-- The public booking reference is shared by all rooms on the same reservation.
ALTER TABLE room_commitment ADD COLUMN booking_reference text;
ALTER TABLE hotel ADD COLUMN inventory_prepared_on date;
