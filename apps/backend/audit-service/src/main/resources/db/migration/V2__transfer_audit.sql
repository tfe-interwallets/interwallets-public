ALTER TABLE audit_event ADD COLUMN event_sequence bigint CHECK (event_sequence > 0);
CREATE UNIQUE INDEX audit_transfer_sequence ON audit_event(resource_ref, event_sequence)
    WHERE event_sequence IS NOT NULL;
