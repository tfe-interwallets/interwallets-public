-- Reset only the synthetic ledger and its related seed data, without CASCADE.
TRUNCATE TABLE operation_receipt, wallet_txn, wallet_balance, wallet;

INSERT INTO wallet (acct, owner_ref, ccy)
VALUES ('B10001', 'customer-2', 'USD'),
       ('B10002', 'customer-2', 'EUR');

-- Integración 3 (RF-16, D-03): epoch millis relative to the reset, as in V3__relative_seed_dates.sql. Reference
-- R = now() - 5 minutes; each transaction is computed from the inserted as_of of B10001 (one reset statement per
-- transaction, so now() would drift) and keeps its original distance to the original as_of (1767225600000).
-- [MOCK-DEMO-INACTIVO] Fixed values before Integración 3: as_of 1767225600000; posted_ms 1767000000000,
-- 1767100000000 and 1767150000000.
INSERT INTO wallet_balance (acct, ledger_minor, as_of)
VALUES ('B10001', 987654, (extract(epoch FROM now() - interval '5 minutes') * 1000)::bigint),
       ('B10002', 125000, (extract(epoch FROM now() - interval '5 minutes') * 1000)::bigint);

INSERT INTO wallet_txn (txn, acct, amt_minor, ccy, kind, posted_ms, memo)
VALUES ('B-TXN-0001', 'B10001', 250000, 'USD', 'C',
        (SELECT as_of FROM wallet_balance WHERE acct = 'B10001') - (1767225600000 - 1767000000000), 'payroll'),
       ('B-TXN-0002', 'B10001', 52000, 'USD', 'D',
        (SELECT as_of FROM wallet_balance WHERE acct = 'B10001') - (1767225600000 - 1767100000000), 'groceries'),
       ('B-TXN-0003', 'B10002', 100000, 'EUR', 'C',
        (SELECT as_of FROM wallet_balance WHERE acct = 'B10001') - (1767225600000 - 1767150000000), 'refund');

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
