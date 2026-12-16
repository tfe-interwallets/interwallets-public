-- An expired lease makes the same event eligible again, preserving its ID and sequence.
ALTER TABLE outbox_event
    ADD COLUMN lease_token uuid,
    ADD COLUMN available_at timestamptz,
    ADD COLUMN failures integer NOT NULL DEFAULT 0 CHECK (failures >= 0);

UPDATE outbox_event
SET available_at = created_at
WHERE available_at IS NULL;
ALTER TABLE outbox_event ALTER COLUMN available_at SET NOT NULL;
ALTER TABLE outbox_event ALTER COLUMN available_at SET DEFAULT CURRENT_TIMESTAMP;

CREATE INDEX idx_outbox_due ON outbox_event (available_at, created_at, id)
    WHERE published_at IS NULL;
CREATE INDEX idx_outbox_pending_sequence ON outbox_event (aggregate_id, event_sequence)
    WHERE published_at IS NULL;
