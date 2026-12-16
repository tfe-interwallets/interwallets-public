-- Keep the original failure while returning the debit to the source.
ALTER TABLE transfer_order ADD COLUMN rejection varchar(16)
    CHECK (rejection IN ('balance', 'provider'));
