-- Reset only the synthetic ledger and its related seed data, without CASCADE.
TRUNCATE TABLE operation_receipt, sim_a_movement, sim_a_balance, sim_a_account;

INSERT INTO sim_a_account (id, holder_ref, currency, label)
VALUES ('A-0001', 'customer-1', 'ARS', 'Cuenta principal'),
       ('A-0002', 'customer-1', 'USD', 'Cuenta viajera');

-- Integración 3 (RF-16, D-03): dates relative to the reset, as in V3__relative_seed_dates.sql. Reference instant
-- R = now() - 5 minutes; each movement is computed from the inserted balance of A-0001 (one reset statement per
-- transaction, so now() would drift) and keeps its original distance to the original balance instant
-- (2026-02-01T10:15:00Z). [MOCK-DEMO-INACTIVO] Fixed dates before Integración 3: balances 2026-02-01T10:15:00Z;
-- movements 2026-01-15T09:00, 01-20T12:30, 01-28T18:05, 01-22T08:10 and 01-30T16:45 (UTC).
INSERT INTO sim_a_balance (account_id, available_amount, updated_at)
VALUES ('A-0001', 1250.7500, now() - interval '5 minutes'),
       ('A-0002', 480.0000, now() - interval '5 minutes');

INSERT INTO sim_a_movement (id, account_id, amount, currency, direction, occurred_at, description)
VALUES ('A-MOV-0001', 'A-0001', 500.0000, 'ARS', 'CREDIT',
        (SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001') - (timestamptz '2026-02-01T10:15:00Z' - timestamptz '2026-01-15T09:00:00Z'), 'Depósito'),
       ('A-MOV-0002', 'A-0001', 120.5000, 'ARS', 'DEBIT',
        (SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001') - (timestamptz '2026-02-01T10:15:00Z' - timestamptz '2026-01-20T12:30:00Z'), 'Compra'),
       ('A-MOV-0003', 'A-0001', 300.0000, 'ARS', 'CREDIT',
        (SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001') - (timestamptz '2026-02-01T10:15:00Z' - timestamptz '2026-01-28T18:05:00Z'), 'Transferencia recibida'),
       ('A-MOV-0004', 'A-0002', 80.0000, 'USD', 'DEBIT',
        (SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001') - (timestamptz '2026-02-01T10:15:00Z' - timestamptz '2026-01-22T08:10:00Z'), 'Suscripción'),
       ('A-MOV-0005', 'A-0002', 200.0000, 'USD', 'CREDIT',
        (SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001') - (timestamptz '2026-02-01T10:15:00Z' - timestamptz '2026-01-30T16:45:00Z'), 'Reembolso');

INSERT INTO sim_a_account (id, holder_ref, currency, label)
VALUES ('A-0003', 'customer-1', 'ARS', 'Ahorros'),
       ('A-1001', 'customer-11', 'ARS', 'Cuenta principal'),
       ('A-2001', 'customer-21', 'ARS', 'Cuenta principal');

INSERT INTO sim_a_balance (account_id, available_amount, updated_at)
VALUES ('A-0003', 25000, now() - interval '5 minutes'),
       ('A-1001', 1000, now() - interval '5 minutes'),
       ('A-2001', 1000, now() - interval '5 minutes');

INSERT INTO sim_a_movement (id, account_id, amount, currency, direction, occurred_at, description)
SELECT 'OPEN-' || account_id, account_id, available_amount, 'ARS', 'CREDIT', updated_at, 'Saldo inicial'
FROM sim_a_balance WHERE account_id IN ('A-0003', 'A-1001', 'A-2001');
