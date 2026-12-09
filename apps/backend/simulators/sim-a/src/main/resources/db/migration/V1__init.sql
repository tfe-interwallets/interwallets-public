CREATE TABLE sim_a_account
(
    id         varchar(32) NOT NULL,
    holder_ref varchar(64) NOT NULL,
    currency   varchar(3)  NOT NULL,
    label      varchar(64),
    CONSTRAINT pk_sim_a_account PRIMARY KEY (id)
);

CREATE TABLE sim_a_balance
(
    account_id       varchar(32)    NOT NULL,
    available_amount numeric(19, 4) NOT NULL,
    updated_at       timestamptz    NOT NULL,
    CONSTRAINT pk_sim_a_balance PRIMARY KEY (account_id),
    CONSTRAINT fk_sim_a_balance_account FOREIGN KEY (account_id) REFERENCES sim_a_account (id) ON DELETE CASCADE
);

CREATE TABLE sim_a_movement
(
    id          varchar(64)    NOT NULL,
    account_id  varchar(32)    NOT NULL,
    amount      numeric(19, 4) NOT NULL,
    currency    varchar(3)     NOT NULL,
    direction   varchar(8)     NOT NULL,
    occurred_at timestamptz    NOT NULL,
    description varchar(128),
    CONSTRAINT pk_sim_a_movement PRIMARY KEY (id),
    CONSTRAINT fk_sim_a_movement_account FOREIGN KEY (account_id) REFERENCES sim_a_account (id) ON DELETE CASCADE,
    CONSTRAINT ck_sim_a_movement_direction CHECK (direction IN ('DEBIT', 'CREDIT'))
);

CREATE INDEX idx_sim_a_movement_account_date ON sim_a_movement (account_id, occurred_at DESC);
