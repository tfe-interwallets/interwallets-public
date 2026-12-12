-- Integración 3 (RF-16, D-03): seed dates relative to the moment the data is loaded, instead of fixed dates.
-- With the fixed dates of V2 every balance was older than the 24 h threshold of query-service, so "stale data"
-- never told anything apart. The reference instant R is now() - 5 minutes: the balances are updated at R and each
-- movement keeps its original distance to the original balance instant (2026-02-01T10:15:00Z).
-- Stale data on purpose: POST /sim-admin?staleData=true. Same expressions as db/sim-reset.sql.
-- V2 is not edited so the Flyway checksum of existing databases does not change.

UPDATE sim_a_balance
SET updated_at = now() - interval '5 minutes'
WHERE account_id IN ('A-0001', 'A-0002');

UPDATE sim_a_movement
SET occurred_at = (SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001')
    - (timestamptz '2026-02-01T10:15:00Z' - CASE id
        WHEN 'A-MOV-0001' THEN timestamptz '2026-01-15T09:00:00Z'
        WHEN 'A-MOV-0002' THEN timestamptz '2026-01-20T12:30:00Z'
        WHEN 'A-MOV-0003' THEN timestamptz '2026-01-28T18:05:00Z'
        WHEN 'A-MOV-0004' THEN timestamptz '2026-01-22T08:10:00Z'
        WHEN 'A-MOV-0005' THEN timestamptz '2026-01-30T16:45:00Z'
    END)
WHERE id IN ('A-MOV-0001', 'A-MOV-0002', 'A-MOV-0003', 'A-MOV-0004', 'A-MOV-0005');
