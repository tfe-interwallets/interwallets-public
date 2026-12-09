CREATE TABLE transfer_order
(
    id                uuid           NOT NULL,
    user_id           uuid           NOT NULL,
    source_account_id uuid           NOT NULL,
    dest_account_id   uuid           NOT NULL,
    amount            numeric(19, 4) NOT NULL,
    currency          varchar(3)     NOT NULL,
    status            varchar(32)    NOT NULL,
    version           bigint         NOT NULL DEFAULT 0,
    created_at        timestamptz    NOT NULL,
    updated_at        timestamptz    NOT NULL,
    CONSTRAINT pk_transfer_order PRIMARY KEY (id),
    CONSTRAINT ck_transfer_order_amount CHECK (amount > 0),
    CONSTRAINT ck_transfer_order_status CHECK (status IN
        ('CREATED', 'DEBITED', 'COMPLETED', 'PENDING_VERIFICATION', 'REJECTED', 'COMPENSATING'))
);

CREATE INDEX idx_transfer_order_user_id ON transfer_order (user_id);

CREATE TABLE transfer_leg
(
    id           uuid        NOT NULL,
    order_id     uuid        NOT NULL,
    type         varchar(16) NOT NULL,
    provider_ref varchar(128),
    status       varchar(16) NOT NULL,
    attempts     integer     NOT NULL DEFAULT 0,
    CONSTRAINT pk_transfer_leg PRIMARY KEY (id),
    CONSTRAINT fk_transfer_leg_order FOREIGN KEY (order_id) REFERENCES transfer_order (id) ON DELETE CASCADE,
    CONSTRAINT ck_transfer_leg_type CHECK (type IN ('DEBIT', 'CREDIT')),
    CONSTRAINT ck_transfer_leg_status CHECK (status IN ('PENDING', 'CONFIRMED', 'FAILED', 'UNKNOWN'))
);

CREATE INDEX idx_transfer_leg_order_id ON transfer_leg (order_id);

CREATE TABLE idempotency_record
(
    user_id      uuid         NOT NULL,
    idem_key     varchar(128) NOT NULL,
    request_hash varchar(128) NOT NULL,
    order_id     uuid         NOT NULL,
    CONSTRAINT pk_idempotency_record PRIMARY KEY (user_id, idem_key),
    CONSTRAINT uk_idempotency_record_order UNIQUE (order_id),
    CONSTRAINT fk_idempotency_record_order FOREIGN KEY (order_id) REFERENCES transfer_order (id) ON DELETE CASCADE
);

CREATE TABLE outbox_event
(
    id           uuid        NOT NULL,
    aggregate_id uuid        NOT NULL,
    type         varchar(64) NOT NULL,
    payload      jsonb       NOT NULL,
    created_at   timestamptz NOT NULL,
    published_at timestamptz,
    CONSTRAINT pk_outbox_event PRIMARY KEY (id)
);

CREATE INDEX idx_outbox_event_unpublished ON outbox_event (created_at) WHERE published_at IS NULL;
