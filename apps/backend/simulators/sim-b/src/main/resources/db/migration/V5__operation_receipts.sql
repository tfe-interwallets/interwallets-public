CREATE TABLE operation_receipt (
    reference uuid PRIMARY KEY,
    account varchar(32) NOT NULL,
    holder varchar(64) NOT NULL,
    kind varchar(8) NOT NULL CHECK (kind IN ('DEBIT','CREDIT','REFUND')),
    cents bigint NOT NULL CHECK (cents > 0),
    currency varchar(3) NOT NULL,
    original_debit uuid,
    refunded boolean NOT NULL DEFAULT false,
    status varchar(10) NOT NULL DEFAULT 'UNKNOWN' CHECK (status IN ('UNKNOWN','FAILED','CONFIRMED')),
    receipt varchar(64),
    rejection varchar(16)
);
