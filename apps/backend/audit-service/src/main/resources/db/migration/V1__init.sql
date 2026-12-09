CREATE TABLE audit_event
(
    id           uuid         NOT NULL,
    occurred_at  timestamptz  NOT NULL,
    trace_id     varchar(64),
    user_id      uuid,
    action       varchar(128) NOT NULL,
    resource_ref varchar(256),
    outcome      varchar(32)  NOT NULL,
    prev_hash    varchar(128),
    hash         varchar(128) NOT NULL,
    CONSTRAINT pk_audit_event PRIMARY KEY (id)
);

CREATE INDEX idx_audit_event_occurred_at ON audit_event (occurred_at);
CREATE INDEX idx_audit_event_user_id ON audit_event (user_id);
CREATE INDEX idx_audit_event_trace_id ON audit_event (trace_id);

-- Application role: append-only. The migration runs as the database owner (audit), while the
-- runtime datasource connects as audit_app. The password comes from a Flyway placeholder backed
-- by AUDIT_APP_DB_PASSWORD; no secret is committed.
DO
$$
    BEGIN
        IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'audit_app') THEN
            CREATE ROLE audit_app LOGIN PASSWORD '${audit_app_password}';
        END IF;
    END
$$;

DO
$$
    BEGIN
        EXECUTE format('GRANT CONNECT ON DATABASE %I TO audit_app', current_database());
    END
$$;

GRANT USAGE ON SCHEMA public TO audit_app;

-- PostgreSQL privileges are the real guard: no UPDATE and no DELETE for the app role.
REVOKE ALL ON audit_event FROM PUBLIC;
GRANT SELECT, INSERT ON audit_event TO audit_app;
REVOKE UPDATE, DELETE, TRUNCATE ON audit_event FROM audit_app;
