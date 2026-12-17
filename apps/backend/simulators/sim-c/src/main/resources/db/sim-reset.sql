-- Reset only the synthetic ledger and its related seed data, without CASCADE.
TRUNCATE TABLE movimiento_cuenta, saldo_cuenta, cuenta;

INSERT INTO cuenta (numero, titular_ref, moneda)
VALUES ('10001', 'cliente-3', 'EUR'),
       ('10002', 'cliente-3', 'ARS');

INSERT INTO saldo_cuenta (numero, saldo_centavos, actualizado_en)
VALUES ('10001', 152000, DATE '2026-02-01'),
       ('10002', 8750000, DATE '2026-02-01');

INSERT INTO movimiento_cuenta (movimiento, numero, importe_centavos, moneda, tipo, fecha, detalle)
VALUES ('C-MOV-0001', '10001', 50000, 'EUR', 'CREDITO', DATE '2026-01-15', 'Nomina'),
       ('C-MOV-0002', '10001', 12050, 'EUR', 'DEBITO', DATE '2026-01-20', 'Supermercado'),
       ('C-MOV-0003', '10002', 3000000, 'ARS', 'CREDITO', DATE '2026-01-28', 'Transferencia');
