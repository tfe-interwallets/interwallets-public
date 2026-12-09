CREATE TABLE provider
(
    code   varchar(64)  NOT NULL,
    name   varchar(128) NOT NULL,
    status varchar(16)  NOT NULL,
    CONSTRAINT pk_provider PRIMARY KEY (code),
    CONSTRAINT ck_provider_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE provider_capability
(
    provider_code varchar(64) NOT NULL,
    resource      varchar(64) NOT NULL,
    operation     varchar(64) NOT NULL,
    supported     boolean     NOT NULL,
    auth_mode     varchar(16) NOT NULL,
    CONSTRAINT pk_provider_capability PRIMARY KEY (provider_code, resource, operation),
    CONSTRAINT fk_provider_capability_provider FOREIGN KEY (provider_code) REFERENCES provider (code) ON DELETE CASCADE,
    CONSTRAINT ck_provider_capability_auth_mode CHECK (auth_mode IN ('OAUTH2', 'API_KEY', 'HMAC'))
);

CREATE INDEX idx_provider_capability_provider ON provider_capability (provider_code);
