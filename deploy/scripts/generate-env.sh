#!/usr/bin/env bash
# Creates deploy/.env from .env.example and fills every empty value with a
# random hex secret. Run it once on the server; it never overwrites a .env.
set -euo pipefail

deploy_dir="$(cd "$(dirname "$0")/.." && pwd)"
template="$deploy_dir/.env.example"
target="$deploy_dir/.env"

if [[ -e "$target" ]]; then
  echo "$target already exists; edit it instead of regenerating secrets." >&2
  exit 1
fi

umask 077
while IFS= read -r line || [[ -n "$line" ]]; do
  if [[ "$line" =~ ^([A-Z0-9_]+)=$ && "${BASH_REMATCH[1]}" != "KAFKA_FUNCTIONS" ]]; then
    printf '%s=%s\n' "${BASH_REMATCH[1]}" "$(openssl rand -hex 32)"
  else
    printf '%s\n' "$line"
  fi
done <"$template" >"$target"

echo "Created $target (mode 600). Set APP_DOMAIN, AUTH_DOMAIN and IMAGE_REGISTRY before deploying."
