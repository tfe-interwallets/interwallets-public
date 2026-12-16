#!/usr/bin/env bash
# Offline configuration tests. No deploy/.env, daemon, server or persistent secrets.
set -euo pipefail
cd "$(dirname "$0")/../.."
source deploy/scripts/transfer-config.sh

expect_rejection() {
  if (configure_transfers) 2>/dev/null; then
    echo "Unexpected success: $1" >&2
    exit 1
  fi
}

compose_files=(compose.yml compose.production.yml)
TRANSFER_MODE=off
configure_transfers
[[ ${#compose_files[@]} == 2 ]]
TRANSFER_MODE=prepare
configure_transfers
[[ ${compose_files[2]} == compose.transfer-otp.yml ]]
TRANSFER_MODE=unknown
expect_rejection "unknown mode"

TRANSFER_MODE=active
TRANSFER_REALM_VERIFIED=false
expect_rejection "unverified realm"
TRANSFER_REALM_VERIFIED=true
TRANSFER_PRIMARY_SUBJECT=3e4ce7bf-f1ba-49d1-85fa-ba4524001f05
TRANSFER_SECONDARY_SUBJECT=6afdd818-95d3-4a4c-8539-1e43c4a1f08b
TRANSFER_READER_SUBJECT=
unset IW_BROKER_ADMIN
expect_rejection "missing credentials"
IW_BROKER_ADMIN=$(openssl rand -hex 32)
IW_BROKER_TRANSFER=$(openssl rand -hex 32)
IW_BROKER_AUDIT=$(openssl rand -hex 32)
TRANSFER_CLIENT_SECRET=$(openssl rand -hex 32)
TRANSFER_GRANT_PRIVATE_KEY=$(openssl genpkey -algorithm ED25519 -outform DER | openssl base64 -A)
TRANSFER_GRANT_PUBLIC_KEY=$(printf '%s' "$TRANSFER_GRANT_PRIVATE_KEY" | openssl base64 -d -A |
  openssl pkey -inform DER -pubout -outform DER | openssl base64 -A)
IW_BROKER_AUDIT="$IW_BROKER_ADMIN" expect_rejection "credential reuse"
TRANSFER_GRANT_PUBLIC_KEY=invalid expect_rejection "wrong public key"
TRANSFER_GRANT_PRIVATE_KEY=invalid expect_rejection "wrong private key"

TRANSFER_PRIMARY_SUBJECT= expect_rejection "missing primary subject"
TRANSFER_PRIMARY_SUBJECT=unknown expect_rejection "malformed subject"
TRANSFER_READER_SUBJECT="$TRANSFER_SECONDARY_SUBJECT" expect_rejection "duplicate subject"
compose_files=(compose.yml compose.production.yml)
configure_transfers
[[ "${compose_files[*]}" == "compose.yml compose.production.yml compose.transfer-otp.yml compose.transfer-kafka.yml compose.transfer.yml" ]]
echo "Transfer configuration checks passed"
