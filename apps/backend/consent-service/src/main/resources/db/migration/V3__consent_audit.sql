-- The event and its delivery receipt have different lifetimes and permissions.
CREATE TABLE consent_audit_event (
    id uuid PRIMARY KEY,
    occurred_at timestamptz NOT NULL,
    actor_sub varchar(255) NOT NULL,
    link_id uuid NOT NULL,
    action varchar(128) NOT NULL,
    outcome varchar(32) NOT NULL
);
CREATE INDEX consent_audit_timeline ON consent_audit_event (occurred_at, id);
CREATE INDEX consent_audit_subject ON consent_audit_event (actor_sub, occurred_at);

CREATE TABLE consent_audit_delivery (
    event_id uuid PRIMARY KEY REFERENCES consent_audit_event(id),
    delivered_at timestamptz NOT NULL DEFAULT now()
);

CREATE FUNCTION reject_consent_audit_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Consent audit history is append-only';
END;
$$;

CREATE TRIGGER consent_audit_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON consent_audit_event
    FOR EACH STATEMENT EXECUTE FUNCTION reject_consent_audit_change();
