#!/usr/bin/env bash
# DAST with OWASP ZAP (M-01, RNF-45). Used by .github/workflows/dast.yml and by
# a local run (Git Bash or Linux). Never against the VPS.
#
# 1. Starts the public stack with *.localhost domains plus compose-tests/compose.dast.yml,
#    under its own project name (default interwallets-dast).
# 2. Creates a throwaway Keycloak client (interwallets-dast, password grant) in
#    the running realm and gets a token for wallet.user. The realm file is not
#    touched, so production never has this client.
# 3. Downloads each MVC service's OpenAPI spec (springdoc, behind the JWT).
# 4. Runs ZAP as an ephemeral container on the Compose network:
#      zap-baseline  (passive)              -> https://app.localhost through Caddy
#      zap-api-scan  (active, authenticated) -> each spec, sent through api-gateway:8080
# 5. Stops the stack and removes its volumes.
#
# Reports: build/reports/zap/ (git-ignored). The token and secrets are never printed.
#
# Needs deploy/.env with APP_DOMAIN=app.localhost and AUTH_DOMAIN=auth.localhost
# (scripts/generate-env.sh, then edit both domains).
#
# Environment:
#   DAST_PROJECT          Compose project name (default interwallets-dast)
#   DAST_SKIP_BUILD=1     use images already built (IMAGE_REGISTRY/IMAGE_TAG of .env)
#   DAST_KEEP_STACK=1     leave the stack running at the end
#   DAST_SERVICES         services to scan (default: the five MVC services)
#   DAST_ACTIVE_MINUTES   active-scan limit per service (default 8)
#   ZAP_IMAGE             default ghcr.io/zaproxy/zaproxy:stable
#   CURL_IMAGE            default curlimages/curl:8.17.0
set -euo pipefail

deploy_dir="$(cd "$(dirname "$0")/.." && pwd)"
repo_dir="$(cd "$deploy_dir/.." && pwd)"
out="$repo_dir/build/reports/zap"
project="${DAST_PROJECT:-interwallets-dast}"
network="${project}_default"
zap_image="${ZAP_IMAGE:-ghcr.io/zaproxy/zaproxy:stable}"
curl_image="${CURL_IMAGE:-curlimages/curl:8.17.0}"
caddy_ip=172.30.250.10 # pinned by compose.local.yml
read -r -a services <<<"${DAST_SERVICES:-consent-service query-service transfer-service integration-service audit-service}"

declare -A service_port=(
  [consent-service]=8082 [transfer-service]=8083 [integration-service]=8084
  [query-service]=8085 [audit-service]=8086
)

log() { printf '\n==> %s\n' "$*"; }
die() { printf 'dast.sh: %s\n' "$*" >&2; exit 1; }

# Git Bash: keep container paths (/zap/wrk) as they are and give Docker a Windows path.
host_out="$out"
if command -v cygpath >/dev/null 2>&1; then
  export MSYS_NO_PATHCONV=1
  host_out="$(cygpath -m "$out")"
fi

env_file="$deploy_dir/.env"
[[ -f "$env_file" ]] || die "$env_file not found. Run scripts/generate-env.sh and set the *.localhost domains."
env_value() { sed -n "s/^$1=//p" "$env_file" | tail -n 1 | tr -d '\r'; }
[[ "$(env_value APP_DOMAIN)" == app.localhost && "$(env_value AUTH_DOMAIN)" == auth.localhost ]] ||
  die "deploy/.env must have APP_DOMAIN=app.localhost and AUTH_DOMAIN=auth.localhost (DAST only runs on the local stack)."
test_password="$(env_value INTERWALLETS_TEST_USER_PASSWORD)"
[[ -n "$test_password" ]] || die "INTERWALLETS_TEST_USER_PASSWORD is empty in deploy/.env."

# compose.local.yml pins the subnet; another stack that already uses it would make "up" fail.
while read -r name subnet; do
  if [[ "$subnet" == 172.30.250.0/24 && "$name" != "$network" ]]; then
    die "network $name already uses 172.30.250.0/24. Stop that stack (docker compose down, without -v) before the DAST."
  fi
done < <(docker network ls -q | xargs -r docker network inspect \
  --format '{{.Name}} {{range .IPAM.Config}}{{.Subnet}}{{end}}' 2>/dev/null || true)

cd "$deploy_dir"
# Relative to deploy/ (the cd above): with MSYS_NO_PATHCONV, Git Bash would pass /c/... untranslated.
compose=(docker compose --project-name "$project" --env-file .env
  -f compose.yml -f compose.local.yml -f scripts/compose-tests/compose.dast.yml)

cleanup() {
  local rc=$?
  if ((rc != 0)); then
    # Throwaway secrets only; kept with the reports to debug the run.
    "${compose[@]}" logs --no-color >"$out/compose-logs.txt" 2>&1 || true
  fi
  if [[ "${DAST_KEEP_STACK:-0}" == 1 ]]; then
    log "DAST_KEEP_STACK=1: stack $project left running (${compose[*]} down -v to remove it)."
  else
    log "Stopping the DAST stack"
    "${compose[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
  fi
  exit "$rc"
}
trap cleanup EXIT

rm -rf "$out"
mkdir -p "$out/specs"

# Before the stack: if ZAP cannot be downloaded (e.g. no disk space), fail now
# and not after every scan.
if ! docker image inspect "$zap_image" >/dev/null 2>&1; then
  log "Pulling $zap_image"
  docker pull --quiet "$zap_image" || die "could not pull $zap_image."
fi

log "Starting the stack ($project)"
build_flag=--build
[[ "${DAST_SKIP_BUILD:-0}" == 1 ]] && build_flag=--no-build
"${compose[@]}" up --detach "$build_flag" --remove-orphans --wait --wait-timeout 900

log "Waiting for Keycloak to finish bootstrapping"
# The compose.yml health check greps '"UP"', which also matches the "Graceful
# Shutdown" sub-check while the overall status is still DOWN, so --wait can
# return while Keycloak answers 503. Check the overall status instead.
keycloak_ready=no
for _ in $(seq 1 60); do
  if "${compose[@]}" exec -T keycloak bash -c \
    'exec 3<>/dev/tcp/127.0.0.1/9000 &&
     printf "GET /health/ready HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n" >&3 &&
     body="$(cat <&3)" && body="${body//[$'"'"'\r\n\t '"'"']/}" &&
     [[ "$body" == *"{\"status\":\"UP\",\"checks\""* ]]' 2>/dev/null; then
    keycloak_ready=yes
    break
  fi
  sleep 5
done
[[ "$keycloak_ready" == yes ]] || die "Keycloak did not become ready in 5 minutes."

log "Creating the throwaway Keycloak client interwallets-dast"
client_secret="$(openssl rand -hex 32)"
# The script travels over stdin, so the secret never shows up in a process list.
{
  printf 'DAST_SECRET=%q\n' "$client_secret"
  cat <<'KCADM'
set -euo pipefail
kc=/opt/keycloak/bin/kcadm.sh
cfg=/tmp/kcadm-dast.config
trap 'rm -f "$cfg" /tmp/dast-client.json' EXIT
"$kc" config credentials --config "$cfg" --server http://localhost:8080 --realm master \
  --user "$KC_BOOTSTRAP_ADMIN_USERNAME" --password "$KC_BOOTSTRAP_ADMIN_PASSWORD" >/dev/null
# Same scopes and audience as interwallets-web, plus the password grant and a
# one-hour token so it does not expire in the middle of the scan.
cat >/tmp/dast-client.json <<JSON
{
  "clientId": "interwallets-dast",
  "name": "DAST (OWASP ZAP), throwaway stack only",
  "enabled": true,
  "protocol": "openid-connect",
  "publicClient": false,
  "secret": "$DAST_SECRET",
  "standardFlowEnabled": false,
  "implicitFlowEnabled": false,
  "directAccessGrantsEnabled": true,
  "serviceAccountsEnabled": false,
  "attributes": { "access.token.lifespan": "3600" },
  "defaultClientScopes": ["web-origins", "acr", "roles", "profile", "email", "basic", "accounts:read", "transfers:write"],
  "protocolMappers": [{
    "name": "interwallets-api-audience",
    "protocol": "openid-connect",
    "protocolMapper": "oidc-audience-mapper",
    "config": {
      "included.custom.audience": "interwallets-api",
      "access.token.claim": "true",
      "id.token.claim": "false",
      "introspection.token.claim": "true"
    }
  }]
}
JSON
id="$("$kc" get clients --config "$cfg" -r interwallets -q clientId=interwallets-dast --fields id --format csv --noquotes)"
if [[ -z "$id" ]]; then
  "$kc" create clients --config "$cfg" -r interwallets -f /tmp/dast-client.json >/dev/null
  echo "client created"
else
  "$kc" update "clients/$id" --config "$cfg" -r interwallets -f /tmp/dast-client.json
  echo "client reused (secret rotated)"
fi
KCADM
} | "${compose[@]}" exec -T keycloak bash -s

# curl config on stdin: the password, secret and token never reach the command line.
curl_quote() { local v="${1//\\/\\\\}"; printf '"%s"' "${v//\"/\\\"}"; }
net_curl() { docker run --rm -i --network "$network" "$curl_image" --silent --show-error --fail --max-time 60 -K -; }

log "Getting a token for wallet.user"
token_json="$(
  {
    echo 'url = "http://keycloak:8080/realms/interwallets/protocol/openid-connect/token"'
    echo 'data = "grant_type=password"'
    echo 'data = "client_id=interwallets-dast"'
    echo "data-urlencode = $(curl_quote "client_secret=$client_secret")"
    echo 'data-urlencode = "username=wallet.user"'
    echo "data-urlencode = $(curl_quote "password=$test_password")"
    echo 'data-urlencode = "scope=openid accounts:read transfers:write"'
  } | net_curl
)" || die "Keycloak did not issue a token (check the interwallets-dast client and wallet.user)."
token="$(sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p' <<<"$token_json")"
unset token_json
[[ -n "$token" ]] || die "the Keycloak answer has no access_token."
[[ -n "${GITHUB_ACTIONS:-}" ]] && echo "::add-mask::$token"

log "Downloading the OpenAPI specs"
for svc in "${services[@]}"; do
  port="${service_port[$svc]:-}"
  [[ -n "$port" ]] || die "unknown service in DAST_SERVICES: $svc"
  {
    echo "url = \"http://$svc:$port/v3/api-docs\""
    echo "header = $(curl_quote "Authorization: Bearer $token")"
  } | net_curl >"$out/specs/$svc.json" || die "$svc did not serve /v3/api-docs (is SPRINGDOC_ENABLED on?)."
  printf '  %-20s %s bytes\n' "$svc" "$(wc -c <"$out/specs/$svc.json" | tr -d ' ')"
done

rules_args=()
if [[ -f "$repo_dir/.zap/rules.tsv" ]]; then
  cp "$repo_dir/.zap/rules.tsv" "$out/rules.tsv"
  rules_args=(-c rules.tsv)
fi
# ZAP runs as uid 1000 and writes its reports into the mounted folder.
chmod -R a+rwX "$out"

zap() {
  docker run --rm --network "$network" \
    --add-host "app.localhost:$caddy_ip" --add-host "auth.localhost:$caddy_ip" \
    -v "$host_out:/zap/wrk:rw" "$@"
}

# Exit codes of the packaged scans: 0 clean, 2 warnings only (also 0 with -I),
# 1 at least one FAIL rule (.zap/rules.tsv), 3 any other error.
failures=0
check_rc() {
  local name="$1" rc="$2"
  case "$rc" in
    0 | 2) printf '  ok    %s\n' "$name" ;;
    1) printf '  FAIL  %s (alerts marked FAIL in .zap/rules.tsv)\n' "$name"; failures=$((failures + 1)) ;;
    *) printf '  ERROR %s (exit %s)\n' "$name" "$rc"; failures=$((failures + 1)) ;;
  esac
}

log "ZAP baseline (passive) on https://app.localhost"
rc=0
zap "$zap_image" zap-baseline.py -t https://app.localhost \
  -r web-baseline.html -J web-baseline.json "${rules_args[@]}" -I || rc=$?
check_rc web-baseline "$rc"

# The token goes in as ZAP_AUTH_HEADER_VALUE (inherited by name, value not in
# the docker command line); the packaged scans add it as the Authorization header.
export ZAP_AUTH_HEADER_VALUE="Bearer $token"
for svc in "${services[@]}"; do
  log "ZAP API scan (active, authenticated) of $svc through api-gateway"
  rc=0
  zap -e ZAP_AUTH_HEADER_VALUE -e ZAP_AUTH_HEADER=Authorization \
    "$zap_image" zap-api-scan.py -t "/zap/wrk/specs/$svc.json" -f openapi \
    -O http://api-gateway:8080 \
    -r "api-$svc.html" -J "api-$svc.json" "${rules_args[@]}" -I \
    -z "-config scanner.maxScanDurationInMins=${DAST_ACTIVE_MINUTES:-8}" || rc=$?
  check_rc "api-$svc" "$rc"
done
unset ZAP_AUTH_HEADER_VALUE token

# Alert summary per report (High/Medium/Low/Informational), for the CI summary.
if command -v jq >/dev/null 2>&1; then
  {
    echo "| Report | High | Medium | Low | Info |"
    echo "|---|---:|---:|---:|---:|"
    for json in "$out"/*.json; do
      [[ -f "$json" ]] || continue
      jq -r --arg name "$(basename "$json" .json)" '
        [.site[]?.alerts[]?.riskcode] as $r
        | [$name] + ([3, 2, 1, 0] | map(tostring as $c | [$r[] | select(. == $c)] | length))
        | "| " + (map(tostring) | join(" | ")) + " |"' "$json"
    done
  } >"$out/summary.md"
  cat "$out/summary.md"
fi

log "Reports in $out"
((failures == 0)) || die "$failures scan(s) failed."
