CREATE TABLE provider_link
(
    id            uuid        NOT NULL,
    user_id       uuid        NOT NULL,
    provider_code varchar(64) NOT NULL,
    status        varchar(16) NOT NULL,
    linked_at     timestamptz NOT NULL,
    revoked_at    timestamptz,
    CONSTRAINT pk_provider_link PRIMARY KEY (id),
    CONSTRAINT ck_provider_link_status CHECK (status IN ('ACTIVE', 'REVOKED', 'EXPIRED'))
);

CREATE INDEX idx_provider_link_user_id ON provider_link (user_id);

CREATE TABLE consent
(
    id         uuid        NOT NULL,
    link_id    uuid        NOT NULL,
    scopes     varchar(16) NOT NULL,
    granted_at timestamptz NOT NULL,
    expires_at timestamptz,
    revoked_at timestamptz,
    CONSTRAINT pk_consent PRIMARY KEY (id),
    CONSTRAINT fk_consent_link FOREIGN KEY (link_id) REFERENCES provider_link (id) ON DELETE CASCADE,
    CONSTRAINT ck_consent_scopes CHECK (scopes IN ('READ', 'TRANSFER'))
);

CREATE INDEX idx_consent_link_id ON consent (link_id);

CREATE TABLE linked_account
(
    id                  uuid         NOT NULL,
    link_id             uuid         NOT NULL,
    external_account_id varchar(128) NOT NULL,
    currency            varchar(3)   NOT NULL,
    masked_ref          varchar(64)  NOT NULL,
    CONSTRAINT pk_linked_account PRIMARY KEY (id),
    CONSTRAINT fk_linked_account_link FOREIGN KEY (link_id) REFERENCES provider_link (id) ON DELETE CASCADE,
    CONSTRAINT uk_linked_account_external UNIQUE (link_id, external_account_id)
);

CREATE INDEX idx_linked_account_link_id ON linked_account (link_id);

CREATE TABLE provider_credential
(
    id                uuid        NOT NULL,
    link_id           uuid        NOT NULL,
    access_token_enc  bytea       NOT NULL,
    refresh_token_enc bytea,
    key_id            varchar(64),
    expires_at        timestamptz,
    CONSTRAINT pk_provider_credential PRIMARY KEY (id),
    CONSTRAINT uk_provider_credential_link UNIQUE (link_id),
    CONSTRAINT fk_provider_credential_link FOREIGN KEY (link_id) REFERENCES provider_link (id) ON DELETE CASCADE
);
