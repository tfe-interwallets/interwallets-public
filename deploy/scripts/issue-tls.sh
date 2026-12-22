#!/usr/bin/env bash
# Run in the isolated issuer container with an empty bind mount at /out.
set -euo pipefail
umask 077
cd /out
[[ -z "$(ls -A)" ]] || { echo 'Choose an empty TLS directory' >&2; exit 1; }
for host in "$APP_DOMAIN" "$AUTH_DOMAIN"; do
  [[ "$host" =~ ^[a-zA-Z0-9.-]+$ ]] || exit 1
done
# The signing key is never written to the output volume.
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 366 \
  -subj '/CN=InterWallets internal CA' -addext 'basicConstraints=critical,CA:TRUE' \
  -addext 'keyUsage=critical,keyCertSign,cRLSign' -keyout /tmp/issuer.key -out ca.crt
cp "$JAVA_HOME/lib/security/cacerts" trust.jks
keytool -importcert -noprompt -alias interwallets -file ca.crt -keystore trust.jks -storepass changeit
for name in caddy web keycloak eureka-server api-gateway consent-service transfer-service \
  integration-service query-service audit-service sim-a sim-b sim-c postgres redis kafka transfer-kafka; do
  mkdir "$name"
  san="DNS:$name"
  if [[ "$name" == caddy ]]; then san="$san,DNS:$APP_DOMAIN,DNS:$AUTH_DOMAIN"; fi
  if [[ "$name" == web && "$APP_DOMAIN" == localhost ]]; then san="$san,DNS:localhost"; fi
  printf 'subjectAltName=%s\nbasicConstraints=critical,CA:FALSE\nkeyUsage=critical,digitalSignature\nextendedKeyUsage=serverAuth\n' "$san" > /tmp/ext
  openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -subj "/CN=$name" \
    -keyout "$name/key.pem" -out /tmp/leaf.csr
  openssl x509 -req -in /tmp/leaf.csr -CA ca.crt -CAkey /tmp/issuer.key -CAserial /tmp/serial \
    -CAcreateserial -days 180 -extfile /tmp/ext -out "$name/cert.pem"
  openssl verify -CAfile ca.crt -verify_hostname "$name" "$name/cert.pem"
  if [[ "$name" == *kafka ]]; then cat "$name/key.pem" "$name/cert.pem" > "$name/broker.pem"; fi
  # Only this subdirectory is mounted into the corresponding unprivileged service.
  chmod 755 "$name"
  chmod 444 "$name"/*
done
chmod 444 ca.crt trust.jks
printf 'security.protocol=SSL\n' > kafka/client.properties
chmod 444 kafka/client.properties
printf 'local all all trust\nhostnossl all all all reject\nhostssl all all all scram-sha-256\n' > postgres/pg_hba.conf
chmod 444 postgres/pg_hba.conf
exit 0
