DELETE FROM wallet_txn;
DELETE FROM wallet_balance;
DELETE FROM wallet;

INSERT INTO wallet (acct, owner_ref, ccy)
VALUES ('B10001', 'customer-2', 'USD'),
       ('B10002', 'customer-2', 'EUR');

INSERT INTO wallet_balance (acct, ledger_minor, as_of)
VALUES ('B10001', 987654, 1767225600000),
       ('B10002', 125000, 1767225600000);

INSERT INTO wallet_txn (txn, acct, amt_minor, ccy, kind, posted_ms, memo)
VALUES ('B-TXN-0001', 'B10001', 250000, 'USD', 'C', 1767000000000, 'payroll'),
       ('B-TXN-0002', 'B10001', 52000, 'USD', 'D', 1767100000000, 'groceries'),
       ('B-TXN-0003', 'B10002', 100000, 'EUR', 'C', 1767150000000, 'refund');
