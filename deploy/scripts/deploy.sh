#!/usr/bin/env bash
# Pulls the published images and restarts the stack. Runs on the server from
# any folder. IMAGE_TAG in the environment overrides the value in deploy/.env.
set -euo pipefail

deploy_dir="$(cd "$(dirname "$0")/.." && pwd)"
cd "$deploy_dir"

if [[ ! -f .env ]]; then
  echo "Missing $deploy_dir/.env. Run scripts/generate-env.sh first." >&2
  exit 1
fi

compose=(docker compose --file compose.yml)

echo "==> Validating configuration (tag: ${IMAGE_TAG:-from .env})"
"${compose[@]}" config --quiet

echo "==> Pulling images"
"${compose[@]}" pull --quiet

echo "==> Starting services"
if ! "${compose[@]}" up --detach --no-build --remove-orphans --wait --wait-timeout 600; then
  echo "Some services did not become healthy:" >&2
  "${compose[@]}" ps >&2
  "${compose[@]}" logs --tail 80 >&2
  exit 1
fi

"${compose[@]}" ps
docker image prune --force >/dev/null

set -a
# shellcheck disable=SC1091
source .env
set +a
"$deploy_dir/scripts/smoke-test.sh" "https://$APP_DOMAIN" "https://$AUTH_DOMAIN"
