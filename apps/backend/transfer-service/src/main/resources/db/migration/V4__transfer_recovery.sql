ALTER TABLE transfer_order
    ADD COLUMN check_attempts integer NOT NULL DEFAULT 0 CHECK (check_attempts >= 0),
    ADD COLUMN correlation_id uuid,
    ADD COLUMN pending_leg varchar(16) CHECK (pending_leg IN ('DEBIT', 'CREDIT', 'COMPENSATION'));

-- Preserve the original correlation on orders registered before recovery was enabled.
UPDATE transfer_order o
SET correlation_id = COALESCE(
    (SELECT (e.payload ->> 'correlationId')::uuid FROM outbox_event e
     WHERE e.aggregate_id = o.id AND e.type = 'TransferCreated' AND e.event_sequence = 1),
    o.id
)
WHERE o.correlation_id IS NULL;
ALTER TABLE transfer_order ALTER COLUMN correlation_id SET NOT NULL;

UPDATE transfer_order o
SET pending_leg = (
    SELECT l.type FROM transfer_leg l WHERE l.order_id = o.id
    AND (l.status = 'UNKNOWN' OR (l.type = 'COMPENSATION' AND l.status = 'FAILED'))
)
WHERE o.status = 'PENDING_VERIFICATION';

-- Also recover interruptions between local commits, before a timeout could be recorded.
UPDATE transfer_order SET next_check_at = COALESCE(next_check_at, updated_at)
WHERE status IN ('CREATED', 'DEBITED', 'COMPENSATING');
