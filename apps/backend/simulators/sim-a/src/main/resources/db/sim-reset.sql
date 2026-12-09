DELETE FROM sim_a_movement;
DELETE FROM sim_a_balance;
DELETE FROM sim_a_account;

INSERT INTO sim_a_account (id, holder_ref, currency, label)
VALUES ('A-0001', 'customer-1', 'ARS', 'Cuenta principal'),
       ('A-0002', 'customer-1', 'USD', 'Cuenta viajera');

INSERT INTO sim_a_balance (account_id, available_amount, updated_at)
VALUES ('A-0001', 1250.7500, '2026-02-01T10:15:00Z'),
       ('A-0002', 480.0000, '2026-02-01T10:15:00Z');

INSERT INTO sim_a_movement (id, account_id, amount, currency, direction, occurred_at, description)
VALUES ('A-MOV-0001', 'A-0001', 500.0000, 'ARS', 'CREDIT', '2026-01-15T09:00:00Z', 'Depósito'),
       ('A-MOV-0002', 'A-0001', 120.5000, 'ARS', 'DEBIT', '2026-01-20T12:30:00Z', 'Compra'),
       ('A-MOV-0003', 'A-0001', 300.0000, 'ARS', 'CREDIT', '2026-01-28T18:05:00Z', 'Transferencia recibida'),
       ('A-MOV-0004', 'A-0002', 80.0000, 'USD', 'DEBIT', '2026-01-22T08:10:00Z', 'Suscripción'),
       ('A-MOV-0005', 'A-0002', 200.0000, 'USD', 'CREDIT', '2026-01-30T16:45:00Z', 'Reembolso');
