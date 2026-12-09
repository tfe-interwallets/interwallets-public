#!/usr/bin/env bash
# Creates one database and one least-privilege login role per service.
# Passwords come from the environment (see docker-compose.yml / .env.example).
set -euo pipefail

create_role_and_db() {
  local role="$1"
  local password="$2"
  local database="$3"
  local createrole="${4:-NOCREATEROLE}"

  psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER}" --dbname postgres <<-SQL
    CREATE ROLE ${role} LOGIN PASSWORD '${password}' NOSUPERUSER NOCREATEDB ${createrole};
    CREATE DATABASE ${database} OWNER ${role};
    REVOKE ALL ON DATABASE ${database} FROM PUBLIC;
    GRANT CONNECT ON DATABASE ${database} TO ${role};
SQL
}

# Audit needs CREATEROLE only because its V1 migration creates the append-only audit_app role.
create_role_and_db consent     "${CONSENT_DB_PASSWORD}"     interwallets_consent
create_role_and_db transfer    "${TRANSFER_DB_PASSWORD}"    interwallets_transfer
create_role_and_db integration "${INTEGRATION_DB_PASSWORD}" interwallets_integration
create_role_and_db audit       "${AUDIT_DB_PASSWORD}"       interwallets_audit     CREATEROLE
create_role_and_db sim_a       "${SIM_A_DB_PASSWORD}"       interwallets_sim_a
create_role_and_db sim_b       "${SIM_B_DB_PASSWORD}"       interwallets_sim_b
create_role_and_db sim_c       "${SIM_C_DB_PASSWORD}"       interwallets_sim_c
create_role_and_db keycloak    "${KEYCLOAK_DB_PASSWORD}"    interwallets_keycloak
