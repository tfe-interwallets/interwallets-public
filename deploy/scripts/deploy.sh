#!/usr/bin/env bash
# Pulls the published images and restarts the stack. Runs on the server from
# any folder. IMAGE_TAG in the environment overrides the value in deploy/.env.
#
# Optional settings in deploy/.env (defaults keep the VPS behaviour):
#   DEPLOY_COMPOSE_FILES  comma-separated Compose files, relative to deploy/.
#                         Default "compose.yml". A local machine with *.localhost
#                         domains uses "compose.yml,compose.local.yml"; a machine
#                         behind a Cloudflare Tunnel uses
#                         "compose.yml,compose.production.yml". Commas, not
#                         spaces: .env is sourced, and an unquoted space breaks it.
#   DEPLOY_PROJECT_NAME   Compose project name. Default: "name:" in compose.yml
#                         ("interwallets"). Use another one on a machine that also
#                         runs the development stack, which has the same name.
#   SMOKE_USE_CADDY_CA    "true" when Caddy signs with its local CA (*.localhost),
#                         so the smoke test trusts that CA.
set -euo pipefail

deploy_dir="$(cd "$(dirname "$0")/.." && pwd)"
cd "$deploy_dir"

if [[ ! -f .env ]]; then
  echo "Missing $deploy_dir/.env. Run scripts/generate-env.sh first." >&2
  exit 1
fi

tag_override="${IMAGE_TAG:-}"
set -a
# shellcheck disable=SC1091
source .env
set +a
if [[ -n "$tag_override" ]]; then
  export IMAGE_TAG="$tag_override"
fi

compose=(docker compose)
IFS=, read -r -a compose_files <<<"${DEPLOY_COMPOSE_FILES:-compose.yml}"
source "$deploy_dir/scripts/transfer-config.sh"
configure_transfers
if [[ ",${DEPLOY_COMPOSE_FILES:-}," != *,compose.local.yml,* ]]; then
  export IW_EDGE_CONFIG=./Caddyfile.tls
  if [[ ",${DEPLOY_COMPOSE_FILES:-}," == *,compose.production.yml,* ]]; then
    export IW_EDGE_CONFIG=./Caddyfile.tunnel
  fi
  compose_files+=(compose.tls.yml compose.tls-health.yml)
  test -s "${IW_TLS_DIR:-./tls}/ca.crt" || { echo "Provision internal TLS before deploying" >&2; exit 1; }
  bash scripts/check-tls.sh
fi
for file in "${compose_files[@]}"; do
  compose+=(--file "$file")
done
if [[ -n "${DEPLOY_PROJECT_NAME:-}" ]]; then
  compose+=(--project-name "$DEPLOY_PROJECT_NAME")
fi

echo "==> Validating configuration (tag: ${IMAGE_TAG:-main} · files: ${compose_files[*]})"
"${compose[@]}" config --quiet

echo "==> Pulling images"
"${compose[@]}" pull --quiet

echo "==> Starting services"
if ! "${compose[@]}" up --detach --no-build --remove-orphans --wait --wait-timeout 600; then
  echo "Some services did not become healthy:" >&2
  "${compose[@]}" ps >&2
  # Keep credentials and signed requests out of CI logs.
  if [[ ${TRANSFER_MODE:-off} == off ]]; then
    "${compose[@]}" logs --tail 80 >&2
  fi
  exit 1
fi

"${compose[@]}" ps
docker image prune --force >/dev/null

if [[ "${SMOKE_USE_CADDY_CA:-false}" == "true" ]]; then
  # MSYS_NO_PATHCONV stops Git Bash on Windows from rewriting the container path.
  # The destination is relative (cwd is deploy_dir): with MSYS_NO_PATHCONV, an
  # absolute Git Bash path like /c/Users/... reaches the native docker CLI
  # unconverted and fails with 'invalid output path'.
  MSYS_NO_PATHCONV=1 "${compose[@]}" cp \
    caddy:/data/caddy/pki/authorities/local/root.crt caddy-local-root.crt
  export SMOKE_CA_FILE="$deploy_dir/caddy-local-root.crt"
fi
"$deploy_dir/scripts/smoke-test.sh" "https://$APP_DOMAIN" "https://$AUTH_DOMAIN"
