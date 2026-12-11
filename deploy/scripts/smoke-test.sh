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
  curl --silent --output /dev/null --write-out '%{http_code}' --max-time 15 "$@"
}

echo "Smoke test: $app_url · $auth_url"

check "web login page responds" 200 "$(status --location "$app_url/login")"
check "HTTP redirects to HTTPS" 308 "$(status "http://${app_url#https://}/login")"

hsts="$(curl --silent --head --max-time 15 "$app_url/login" | grep -ci '^strict-transport-security:')"
check "HSTS header present" 1 "$hsts"

check "BFF rejects anonymous requests" 401 "$(status "$app_url/api/bff/accounts")"
check "unknown BFF routes return 404" 404 "$(status "$app_url/api/bff/internal")"

discovery="$(curl --silent --max-time 15 "$realm_url/.well-known/openid-configuration")"
issuer_ok=no
[[ "$discovery" == *"\"issuer\":\"$realm_url\""* ]] && issuer_ok=yes
check "Keycloak issuer matches public URL" yes "$issuer_ok"

check "Keycloak JWKS responds" 200 "$(status "$realm_url/protocol/openid-connect/certs")"
check "Keycloak admin console is blocked" 404 "$(status "$auth_url/admin/")"

if ((failures > 0)); then
  echo "$failures check(s) failed."
  exit 1
fi
echo "All checks passed."
