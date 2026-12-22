# Plan · Activar Transfer + TOTP en producción

Fecha: 2026-12-16 · Base: `main` @ `7cc7a54` (#44, #45)
Referencia: [production.md](../implementation/transfer-ms-build1/production.md)

## Contexto verificado

- El Deploy de #45 ya corrió bien en `Production-cloudflare`, en modo `off`, con los archivos `compose.yml,compose.production.yml`.
- Servidor: runner `deploy-runner` (máquina `DEPLOY-HOST`). Carpeta `/c/Users/deploy/interwallets`. Proyecto Compose `interwallets-deploy`.
- No hay datos importantes, así que se **reemplaza el realm** por `apps/backend/docker/transfer-realm/realm-interwallets.json`, en vez de configurarlo a mano. Ese realm trae los flujos TOTP, el cliente `transfer-service` y usuarios con UUID fijos (`wallet.user`, `wallet.second`, `wallet.reader`, `platform.admin`, todos con la contraseña `INTERWALLETS_TEST_USER_PASSWORD`).
- El orden es: secretos → `prepare` → importar el realm → `active`. El import necesita `TRANSFER_CLIENT_SECRET` ya cargado en `.env`.

## Paso 1 · Secretos en `.env` (deploy-runner, Git Bash)

```bash
cd ~/interwallets/deploy
cp .env ".env.bak-$(date +%Y%m%d%H%M)"

priv=$(openssl genpkey -algorithm ed25519 -outform DER | openssl base64 -A)
pub=$(printf '%s' "$priv" | openssl base64 -d -A | openssl pkey -inform DER -pubout -outform DER | openssl base64 -A)

sed -i -E '/^#? ?(TRANSFER_MODE|TRANSFER_REALM_VERIFIED|TRANSFER_PRIMARY_SUBJECT|TRANSFER_SECONDARY_SUBJECT|TRANSFER_READER_SUBJECT|TRANSFER_CLIENT_SECRET|TRANSFER_GRANT_PRIVATE_KEY|TRANSFER_GRANT_PUBLIC_KEY|IW_BROKER_ADMIN|IW_BROKER_TRANSFER|IW_BROKER_CONSENT|IW_BROKER_GATEWAY|IW_BROKER_AUDIT)=/d' .env

cat >>.env <<EOF
TRANSFER_MODE=prepare
TRANSFER_REALM_VERIFIED=false
TRANSFER_PRIMARY_SUBJECT=20000000-0000-4000-8000-000000000001
TRANSFER_SECONDARY_SUBJECT=20000000-0000-4000-8000-000000000002
TRANSFER_READER_SUBJECT=20000000-0000-4000-8000-000000000003
TRANSFER_CLIENT_SECRET=$(openssl rand -hex 32)
TRANSFER_GRANT_PRIVATE_KEY=$priv
TRANSFER_GRANT_PUBLIC_KEY=$pub
IW_BROKER_ADMIN=$(openssl rand -hex 32)
IW_BROKER_TRANSFER=$(openssl rand -hex 32)
IW_BROKER_CONSENT=$(openssl rand -hex 32)
IW_BROKER_GATEWAY=$(openssl rand -hex 32)
IW_BROKER_AUDIT=$(openssl rand -hex 32)
EOF
unset priv pub

grep -E '^(TRANSFER_MODE|TRANSFER_REALM_VERIFIED|TRANSFER_.*SUBJECT)=' .env
```

## Paso 2 · Deploy en modo `prepare` (desde cualquier PC con `gh`)

```bash
gh workflow run deploy.yml --ref main
gh run watch "$(gh run list --workflow deploy.yml -L1 --json databaseId -q '.[0].databaseId')"
```

También se puede lanzar desde GitHub: Actions → Deploy → Run workflow → `main`. Al terminar, en deploy-runner:

```bash
docker ps --format '{{.Names}}  {{.Image}}' | grep keycloak
# esperado: ...interwallets-keycloak-otp:sha-7cc7a54
```

## Paso 3 · Reemplazar el realm (deploy-runner, Git Bash)

```bash
cd ~/interwallets/deploy
set -a; source .env; set +a
C=(docker compose -p "${DEPLOY_PROJECT_NAME:-interwallets}")
for f in ${DEPLOY_COMPOSE_FILES//,/ } compose.transfer-otp.yml; do C+=(-f "$f"); done
realm_dir="$(cd ../apps/backend/docker/transfer-realm && pwd -W)"

"${C[@]}" stop keycloak
MSYS_NO_PATHCONV=1 "${C[@]}" run --rm --no-deps \
  -e TRANSFER_CLIENT_SECRET \
  -v "$realm_dir:/opt/keycloak/data/transfer-realm:ro" \
  keycloak import --file /opt/keycloak/data/transfer-realm/realm-interwallets.json --override true
"${C[@]}" up -d --no-build --wait --wait-timeout 600 keycloak
```

Comprobar en `https://auth.interwallets.cloud/admin`, realm `interwallets`:
- Authentication → el flujo de navegador es `iw-browser`.
- Clients → existe `transfer-service`.
- Users → existen `wallet.user`, `wallet.second` y `wallet.reader`, con los ID `20000000-…-0001/2/3`.

## Paso 4 · Modo `active`

En deploy-runner:

```bash
cd ~/interwallets/deploy
sed -i -E 's/^TRANSFER_MODE=.*/TRANSFER_MODE=active/; s/^TRANSFER_REALM_VERIFIED=.*/TRANSFER_REALM_VERIFIED=true/' .env
```

Después, `gh workflow run deploy.yml --ref main` y `gh run watch` como en el paso 2. Si falla la validación de `transfer-config.sh`, el mensaje dice qué variable revisar.

## Paso 5 · Verificación

```bash
# deploy-runner, con C armado como en el paso 3 pero agregando los archivos de active:
C=(docker compose -p "${DEPLOY_PROJECT_NAME:-interwallets}")
for f in ${DEPLOY_COMPOSE_FILES//,/ } compose.transfer-otp.yml compose.transfer-kafka.yml compose.transfer.yml compose.tls.yml compose.tls-health.yml; do C+=(-f "$f"); done
"${C[@]}" ps
"${C[@]}" logs kafka-init | tail -5
"${C[@]}" logs audit-service 2>&1 | grep -i -m3 'audit-transfer-v1'
```

En el navegador:
1. Entrar a `https://app.interwallets.cloud` con `wallet.user`.
2. Ir a Transferencias.
3. En la primera transferencia Keycloak pide registrar el TOTP (QR para Google Authenticator u otra app de autenticación). Ingresar el código.
4. Confirmar una transferencia chica entre cuentas propias y revisar el estado y los saldos.

## Reversión

- `TRANSFER_MODE=prepare` + Deploy: apaga la integración y deja Keycloak con OTP.
- `TRANSFER_MODE=off`: **primero** se reimporta el realm demo (`apps/backend/docker/keycloak/realm-interwallets.json`, igual que en el paso 3 pero montando esa carpeta) y después se hace el Deploy. La imagen original de Keycloak no trae el proveedor `interwallets-record-otp`, así que con el realm nuevo el login se rompería.
