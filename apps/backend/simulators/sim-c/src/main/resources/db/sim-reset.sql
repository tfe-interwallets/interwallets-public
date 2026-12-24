-- Reset only the synthetic ledger and its related seed data, without CASCADE.
TRUNCATE TABLE movimiento_cuenta, saldo_cuenta, cuenta;

INSERT INTO cuenta (numero, titular_ref, moneda)
VALUES ('10001', 'cliente-3', 'EUR'),
       ('10002', 'cliente-3', 'ARS');

-- RF-16, D-03: dates relative to the reset, as in V3__relative_seed_dates.sql. Reference day R = today in
-- America/Argentina/Buenos_Aires; movements keep their distance to the original balance day (2026-02-01).
-- [MOCK-DEMO-INACTIVO] Fixed dates before this change: balances 2026-02-01; movements 2026-01-15, 01-20 and 01-28.
INSERT INTO saldo_cuenta (numero, saldo_centavos, actualizado_en)
VALUES ('10001', 152000, (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date),
       ('10002', 8750000, (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date);

INSERT INTO movimiento_cuenta (movimiento, numero, importe_centavos, moneda, tipo, fecha, detalle)
VALUES ('C-MOV-0001', '10001', 50000, 'EUR', 'CREDITO', (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date - 17, 'Nomina'),
       ('C-MOV-0002', '10001', 12050, 'EUR', 'DEBITO', (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date - 12, 'Supermercado'),
       ('C-MOV-0003', '10002', 3000000, 'ARS', 'CREDITO', (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date - 4, 'Transferencia');
