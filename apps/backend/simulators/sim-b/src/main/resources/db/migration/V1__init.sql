CREATE TABLE wallet
(
    acct      varchar(32) NOT NULL,
    owner_ref varchar(64) NOT NULL,
    ccy       varchar(3)  NOT NULL,
    CONSTRAINT pk_wallet PRIMARY KEY (acct)
);

CREATE TABLE wallet_balance
(
    acct         varchar(32) NOT NULL,
    ledger_minor bigint      NOT NULL,
    as_of        bigint      NOT NULL,
    CONSTRAINT pk_wallet_balance PRIMARY KEY (acct),
    CONSTRAINT fk_wallet_balance_wallet FOREIGN KEY (acct) REFERENCES wallet (acct) ON DELETE CASCADE
);

CREATE TABLE wallet_txn
(
    txn       varchar(64) NOT NULL,
    acct      varchar(32) NOT NULL,
    amt_minor bigint      NOT NULL,
    ccy       varchar(3)  NOT NULL,
    kind      varchar(1)  NOT NULL,
    posted_ms bigint      NOT NULL,
    memo      varchar(128),
    CONSTRAINT pk_wallet_txn PRIMARY KEY (txn),
    CONSTRAINT fk_wallet_txn_wallet FOREIGN KEY (acct) REFERENCES wallet (acct) ON DELETE CASCADE,
    CONSTRAINT ck_wallet_txn_kind CHECK (kind IN ('D', 'C'))
);

CREATE INDEX idx_wallet_txn_account ON wallet_txn (acct, txn);
