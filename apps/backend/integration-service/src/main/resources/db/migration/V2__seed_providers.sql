INSERT INTO provider (code, name, status)
VALUES ('sim-a', 'Simulator A', 'ACTIVE'),
       ('sim-b', 'Simulator B', 'ACTIVE'),
       ('sim-c', 'Simulator C', 'ACTIVE');

INSERT INTO provider_capability (provider_code, resource, operation, supported, auth_mode)
VALUES ('sim-a', 'accounts', 'read', true, 'OAUTH2'),
       ('sim-a', 'balances', 'read', true, 'OAUTH2'),
       ('sim-a', 'movements', 'read', true, 'OAUTH2'),
       ('sim-a', 'transfers', 'debit', true, 'OAUTH2'),
       ('sim-a', 'transfers', 'credit', true, 'OAUTH2'),
       ('sim-b', 'accounts', 'read', true, 'API_KEY'),
       ('sim-b', 'balances', 'read', true, 'API_KEY'),
       ('sim-b', 'movements', 'read', true, 'API_KEY'),
       ('sim-b', 'transfers', 'debit', true, 'API_KEY'),
       ('sim-b', 'transfers', 'credit', true, 'API_KEY'),
       ('sim-c', 'accounts', 'read', true, 'HMAC'),
       ('sim-c', 'balances', 'read', true, 'HMAC'),
       ('sim-c', 'movements', 'read', true, 'HMAC'),
       ('sim-c', 'transfers', 'debit', true, 'HMAC'),
       ('sim-c', 'transfers', 'credit', true, 'HMAC');
