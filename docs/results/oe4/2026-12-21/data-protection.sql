-- Laboratorio aislado de OE4. Ejecutar con psql tras las seis órdenes y antes de retirar el proyecto.
-- Solo se consultan recuentos, permisos y configuración. Los patrones corresponden a Sim-A y Sim-B.
\set ON_ERROR_STOP on
\connect interwallets_consent
BEGIN READ ONLY;
SHOW ssl;
SELECT count(*) AS connections, count(*) FILTER (WHERE ssl) AS tls
FROM pg_stat_ssl JOIN pg_stat_activity USING (pid)
WHERE datname LIKE 'interwallets_%' AND client_addr IS NOT NULL;

SELECT rolname, has_database_privilege(rolname, current_database(), 'CONNECT') AS can_connect,
       has_table_privilege(rolname, 'linked_account', 'SELECT') AS accounts,
       has_table_privilege(rolname, 'provider_credential', 'SELECT') AS credentials
FROM pg_roles WHERE rolcanlogin AND NOT rolsuper ORDER BY rolname;

SELECT rolname, datname
FROM pg_roles r CROSS JOIN pg_database d
WHERE r.rolcanlogin AND NOT r.rolsuper AND d.datname LIKE 'interwallets_%'
  AND d.datdba <> r.oid AND has_database_privilege(r.oid, d.oid, 'CONNECT');

SELECT count(*) AS linked,
       count(*) FILTER (WHERE to_jsonb(a)::text ~ 'A-000[123]|B1000[123]|A-[12]001|B1[12]001') AS markers,
       count(*) FILTER (WHERE to_jsonb(a) ? 'reference_ciphertext' AND to_jsonb(a) ? 'reference_index') AS protected_columns
FROM linked_account a;
SELECT count(*) AS credentials FROM provider_credential;
COMMIT;

\connect interwallets_transfer
BEGIN READ ONLY;
SELECT rolname FROM pg_roles WHERE rolcanlogin AND NOT rolsuper
  AND has_table_privilege(rolname, 'transfer_intent', 'SELECT');
SELECT count(*) AS intents,
       count(*) FILTER (WHERE to_jsonb(t)::text ~ 'A-000[123]|B1000[123]|A-[12]001|B1[12]001') AS markers,
       count(*) FILTER (WHERE consumed_by IS NOT NULL AND to_jsonb(t) ? 'source_mac'
           AND to_jsonb(t)->>'source_mac' IS NULL AND to_jsonb(t)->>'destination_mac' IS NULL) AS cleared,
       count(*) FILTER (WHERE consumed_by IS NOT NULL) AS used
FROM transfer_intent t;
SELECT count(*) AS orders, count(*) FILTER (WHERE to_jsonb(t)::text ~ 'A-000[123]|B1000[123]') AS sample_refs
FROM transfer_order t;
SELECT count(*) AS outbox, count(*) FILTER (WHERE payload::text ~ 'A-000[123]|B1000[123]') AS sample_refs
FROM outbox_event;
COMMIT;

\connect interwallets_audit
BEGIN READ ONLY;
SELECT count(*) AS audit, count(*) FILTER (WHERE to_jsonb(t)::text ~ 'A-000[123]|B1000[123]') AS sample_refs
FROM audit_event t;
COMMIT;
