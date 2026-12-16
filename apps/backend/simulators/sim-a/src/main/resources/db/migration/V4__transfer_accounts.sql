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
