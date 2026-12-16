-- V1 did not require a creation event. Only the first two orders have evidence to look up.
INSERT INTO transfer_order (id, user_id, source_account_id, dest_account_id, amount, currency,
                            status, created_at, updated_at)
SELECT gen_random_uuid(), gen_random_uuid(), gen_random_uuid(), gen_random_uuid(), amount, 'USD',
       status, now(), now()
FROM (VALUES (1, 'PENDING_VERIFICATION'), (2, 'PENDING_VERIFICATION'),
             (3, 'PENDING_VERIFICATION'), (4, 'REJECTED')) AS sample(amount, status);

INSERT INTO transfer_leg (id, order_id, type, status, attempts)
SELECT gen_random_uuid(), id, 'DEBIT', 'CONFIRMED', 1 FROM transfer_order WHERE amount <= 2;

INSERT INTO transfer_leg (id, order_id, type, status, attempts)
SELECT gen_random_uuid(), id, 'CREDIT', 'UNKNOWN', 1 FROM transfer_order WHERE amount <= 2;
