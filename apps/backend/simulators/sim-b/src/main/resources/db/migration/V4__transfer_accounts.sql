INSERT INTO wallet (acct, owner_ref, ccy)
VALUES ('B10003', 'customer-2', 'ARS'),
       ('B11001', 'customer-12', 'ARS'),
       ('B12001', 'customer-22', 'ARS');

INSERT INTO wallet_balance (acct, ledger_minor, as_of)
SELECT acct, CASE WHEN acct = 'B10003' THEN 2500000 ELSE 100000 END,
       (extract(epoch FROM now() - interval '5 minutes') * 1000)::bigint
FROM wallet WHERE acct IN ('B10003', 'B11001', 'B12001');

INSERT INTO wallet_txn (txn, acct, amt_minor, ccy, kind, posted_ms, memo)
SELECT 'OPEN-' || acct, acct, ledger_minor, 'ARS', 'C', as_of, 'opening balance'
FROM wallet_balance WHERE acct IN ('B10003', 'B11001', 'B12001');
