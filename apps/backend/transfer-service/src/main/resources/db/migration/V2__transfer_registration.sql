-- Preserve the opaque JWT subject, as consent-service does.
ALTER TABLE transfer_order RENAME COLUMN user_id TO user_sub;
ALTER TABLE transfer_order
    ALTER COLUMN user_sub TYPE varchar(255) USING user_sub::text,
    ADD CONSTRAINT ck_transfer_accounts_distinct CHECK (source_account_id <> dest_account_id),
    ADD COLUMN next_check_at timestamptz,
    ADD COLUMN check_reserved_until timestamptz;

CREATE INDEX idx_transfer_due_checks ON transfer_order (next_check_at)
    WHERE next_check_at IS NOT NULL;

-- The key is claimed before creating the order. Check its FK at commit.
ALTER TABLE idempotency_record RENAME COLUMN user_id TO user_sub;
ALTER TABLE idempotency_record
    ALTER COLUMN user_sub TYPE varchar(255) USING user_sub::text,
    ALTER CONSTRAINT fk_idempotency_record_order DEFERRABLE INITIALLY DEFERRED;

-- The leg UUID is our stable operation reference. provider_ref is the external receipt.
ALTER TABLE transfer_leg DROP CONSTRAINT ck_transfer_leg_type;
ALTER TABLE transfer_leg
    ADD CONSTRAINT ck_transfer_leg_type CHECK (type IN ('DEBIT', 'CREDIT', 'COMPENSATION')),
    ADD CONSTRAINT uk_transfer_leg_order_type UNIQUE (order_id, type);

ALTER TABLE outbox_event ADD COLUMN event_sequence bigint;

WITH ordered AS (
    SELECT id, row_number() OVER (PARTITION BY aggregate_id ORDER BY created_at, id) AS position
    FROM outbox_event
)
UPDATE outbox_event e SET event_sequence = ordered.position
FROM ordered WHERE e.id = ordered.id;

ALTER TABLE outbox_event
    ALTER COLUMN event_sequence SET NOT NULL,
    ADD CONSTRAINT ck_outbox_sequence_positive CHECK (event_sequence > 0),
    ADD CONSTRAINT uk_outbox_aggregate_sequence UNIQUE (aggregate_id, event_sequence);
