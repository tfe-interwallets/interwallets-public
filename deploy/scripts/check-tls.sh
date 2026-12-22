#!/usr/bin/env bash
# Called from deploy/ before pulling or restarting services.
set -euo pipefail
dir="${IW_TLS_DIR:-./tls}"
out=$(cd "$dir" && (pwd -W 2>/dev/null || pwd))
MSYS_NO_PATHCONV=1 docker run -i --rm --network none --read-only \
  -e APP_DOMAIN -e AUTH_DOMAIN --mount "type=bind,source=$out,target=/tls,readonly" \
  eclipse-temurin:25.0.5.1_2-jre-noble bash -s <<'CHECK'
set -euo pipefail
cd /tls
test -s trust.jks
for host in caddy web keycloak eureka-server api-gateway consent-service transfer-service \
  integration-service query-service audit-service sim-a sim-b sim-c postgres redis kafka transfer-kafka; do
  openssl verify -CAfile ca.crt -verify_hostname "$host" "$host/cert.pem"
  openssl x509 -in "$host/cert.pem" -checkend 604800 -noout
  public=$(openssl x509 -in "$host/cert.pem" -pubkey -noout)
  test "$public" = "$(openssl pkey -in "$host/key.pem" -pubout)"
done
for domain in "$APP_DOMAIN" "$AUTH_DOMAIN"; do
  openssl verify -CAfile ca.crt -verify_hostname "$domain" caddy/cert.pem
done
CHECK
