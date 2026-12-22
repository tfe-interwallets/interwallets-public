-- OIDC subjects are opaque strings, not necessarily UUIDs. Preserve the original user_id contract.
ALTER TABLE audit_event ADD COLUMN actor_sub varchar(255);
CREATE INDEX audit_event_subject_time ON audit_event (actor_sub, occurred_at) WHERE actor_sub IS NOT NULL;
