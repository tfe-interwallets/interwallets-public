#!/usr/bin/env bash
# External smoke test of a deployed environment. Only needs curl.
# Usage: smoke-test.sh https://app.example.com https://auth.example.com
set -uo pipefail

app_url="${1:?app URL required}"
auth_url="${2:?auth URL required}"
app_url="${app_url%/}"
auth_url="${auth_url%/}"
realm_url="$auth_url/realms/interwallets"
failures=0

# SMOKE_CA_FILE: extra CA to trust (Caddy's local CA when testing *.localhost).
curl_opts=(--silent --max-time 15)
if [[ -n "${SMOKE_CA_FILE:-}" ]]; then
  # --ssl-no-revoke: curl on Windows (Schannel) checks revocation, and a local
  # CA publishes no revocation list ("revocation status is unknown").
  curl_opts+=(--cacert "$SMOKE_CA_FILE" --ssl-no-revoke)
fi

check() {
  local name="$1" expected="$2" actual="$3"
  if [[ "$actual" == "$expected" ]]; then
    printf '  ok    %s\n' "$name"
  else
    printf '  FAIL  %s (expected %s, got %s)\n' "$name" "$expected" "$actual"
    failures=$((failures + 1))
  fi
}

status() {
  curl "${curl_opts[@]}" --output /dev/null --write-out '%{http_code}' "$@"
}

echo "Smoke test: $app_url · $auth_url"

check "web login page responds" 200 "$(status --location "$app_url/login")"
check "HTTP redirects to HTTPS" 308 "$(status "http://${app_url#https://}/login")"

hsts="$(curl "${curl_opts[@]}" --head "$app_url/login" | grep -ci '^strict-transport-security:')"
check "HSTS header present" 1 "$hsts"

check "BFF rejects anonymous requests" 401 "$(status "$app_url/api/bff/accounts")"
check "unknown BFF routes return 404" 404 "$(status "$app_url/api/bff/internal")"

# Keycloak can answer 503 for a short while after its health check turns UP
# (seen right after "compose up --wait"), so give it time before judging.
# SMOKE_KEYCLOAK_WAIT: seconds to wait (default 120).
keycloak_deadline=$((SECONDS + ${SMOKE_KEYCLOAK_WAIT:-120}))
until [[ "$(status "$realm_url/protocol/openid-connect/certs")" == 200 ]] ||
  ((SECONDS >= keycloak_deadline)); do
  sleep 5
done

discovery="$(curl "${curl_opts[@]}" "$realm_url/.well-known/openid-configuration")"
issuer_ok=no
[[ "$discovery" == *"\"issuer\":\"$realm_url\""* ]] && issuer_ok=yes
check "Keycloak issuer matches public URL" yes "$issuer_ok"

check "Keycloak JWKS responds" 200 "$(status "$realm_url/protocol/openid-connect/certs")"
check "Keycloak admin console is blocked" 404 "$(status "$auth_url/admin/")"

if [[ ${TRANSFER_MODE:-off} == active ]]; then
  check "Transfer accounts require authentication" 401 "$(status "$app_url/api/bff/transfers/accounts")"
fi

if ((failures > 0)); then
  echo "$failures check(s) failed."
  exit 1
fi
echo "All checks passed."
