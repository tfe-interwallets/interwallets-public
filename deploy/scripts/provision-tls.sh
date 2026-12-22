#!/usr/bin/env bash
# Provision a complete new set. Never write into an existing directory.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -f .env ]]; then
  # shellcheck disable=SC1091
  source .env
fi
: "${APP_DOMAIN:?set APP_DOMAIN}" "${AUTH_DOMAIN:?set AUTH_DOMAIN}"
dir="${1:-${IW_TLS_DIR:-./tls}}"
umask 077
mkdir -m 700 -- "$dir"
out=$(cd "$dir" && (pwd -W 2>/dev/null || pwd))
MSYS_NO_PATHCONV=1 docker run -i --rm --network none --tmpfs /tmp \
  -e APP_DOMAIN="$APP_DOMAIN" -e AUTH_DOMAIN="$AUTH_DOMAIN" \
  --mount "type=bind,source=$out,target=/out" \
  eclipse-temurin:25.0.5.1_2-jre-noble bash -s < scripts/issue-tls.sh
echo 'Internal certificates issued. Store this directory privately and renew before 180 days.'
