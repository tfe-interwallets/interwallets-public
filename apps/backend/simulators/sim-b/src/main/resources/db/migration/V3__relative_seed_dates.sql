-- Integración 3 (RF-16, D-03): seed dates relative to the moment the data is loaded, instead of fixed epoch
-- millis. With the fixed dates of V2 every balance was older than the 24 h threshold of query-service. The
-- reference instant R is now() - 5 minutes, in epoch millis: the balances are as of R and each transaction keeps
-- its original distance to the original as_of (1767225600000 = 2026-01-01T00:00:00Z).
-- Stale data on purpose: POST /sim-admin?staleData=true. Same expressions as db/sim-reset.sql.
-- V2 is not edited so the Flyway checksum of existing databases does not change.

UPDATE wallet_balance
SET as_of = (extract(epoch FROM now() - interval '5 minutes') * 1000)::bigint
WHERE acct IN ('B10001', 'B10002');

UPDATE wallet_txn
SET posted_ms = (SELECT as_of FROM wallet_balance WHERE acct = 'B10001')
    - (1767225600000 - CASE txn
        WHEN 'B-TXN-0001' THEN 1767000000000
        WHEN 'B-TXN-0002' THEN 1767100000000
        WHEN 'B-TXN-0003' THEN 1767150000000
    END)
WHERE txn IN ('B-TXN-0001', 'B-TXN-0002', 'B-TXN-0003');
