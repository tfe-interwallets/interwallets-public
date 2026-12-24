-- RF-16, D-03: seed dates relative to the moment the data is loaded, as in sim-a and sim-b (V3__relative_seed_dates.sql).
-- With the fixed date 2026-02-01 every balance was older than the 24 h threshold of query-service, so Sim-C was always
-- "stale" and never added to the totals. Sim-C stores dates (no time): the adapter reads them as the start of the day
-- in America/Argentina/Buenos_Aires, so the reference day R is today in that zone. Each movement keeps its original
-- distance to the original balance day (2026-02-01): 17, 12 and 4 days before.
-- Stale data on purpose: POST /sim-admin?staleData=true. Same expressions as db/sim-reset.sql.
-- V2 is not edited so the Flyway checksum of existing databases does not change.

UPDATE saldo_cuenta
SET actualizado_en = (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date
WHERE numero IN ('10001', '10002');

UPDATE movimiento_cuenta
SET fecha = (now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date - CASE movimiento
        WHEN 'C-MOV-0001' THEN 17
        WHEN 'C-MOV-0002' THEN 12
        WHEN 'C-MOV-0003' THEN 4
    END
WHERE movimiento IN ('C-MOV-0001', 'C-MOV-0002', 'C-MOV-0003');
