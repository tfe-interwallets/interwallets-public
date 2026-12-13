# Plan: exponer InterWallets a internet con Cloudflare Tunnel

**Estado:** Parte 2 implementada (`deploy/compose.production.yml`, `deploy/Caddyfile.tunnel`, `docs/deployment.md` 4.D). Dominio `.cloud` comprado. Falta la Parte 1 (pasos 4 a 6) y la Parte 3.

Objetivo: que el stack de `deploy/compose.yml`, que corre en la PC con Windows
(self-hosted runner), sea accesible desde internet **sin abrir puertos en el
router** y sin exponer la IP de casa.

## Parte 1. Pasos manuales (los hace el usuario)

### 1. Comprar el dominio en DonWeb
- Si es `.com.ar`, los nameservers (DNS) se cambian en **NIC Argentina**
  (nic.ar → Mi Argentina → Dominios → Delegaciones), no en DonWeb.
- Si es `.com` u otro, se cambian desde el panel de DonWeb.
- No hace falta contratar hosting ni DNS extra.

### 2. Crear la cuenta de Cloudflare y agregar el dominio
1. Crear la cuenta gratis en cloudflare.com.
2. Elegir *Add a domain*, cargar el dominio y elegir el plan **Free**.
3. Si Cloudflare importa registros DNS (por ejemplo, del parking de DonWeb), se pueden
   borrar: después los registros los crea el túnel.
4. Anotar los **2 nameservers** que asigna Cloudflare (`xxx.ns.cloudflare.com`).

### 3. Delegar el dominio a Cloudflare
- Reemplazar los nameservers de DonWeb por los dos de Cloudflare (en DonWeb o en
  NIC.ar, según el paso 1).
- Esperar el mail de Cloudflare de que el dominio está **Active**. Tarda de
  minutos a 24 h; en `.com.ar` puede tardar un poco más.

### 4. Configurar SSL en Cloudflare
- SSL/TLS → Overview → modo **Full (strict)**.

### 5. Crear el túnel
1. Cloudflare → Zero Trust → Networks → Tunnels → *Create a tunnel* → **Cloudflared**.
2. Nombre: `interwallets`.
3. En la pantalla de instalación, elegir **Docker** y copiar **solo el token**, la
   cadena larga que va después de `--token`. **No** ejecutar el comando que muestra:
   el contenedor lo levanta el compose.
4. Guardar el token como una contraseña: no commitearlo ni pegarlo en issues o en el chat.

### 6. Agregar los hostnames públicos del túnel
En el túnel → *Public Hostname* → *Add*, crear dos:

| Subdominio | Dominio | Service | Additional settings → TLS |
|---|---|---|---|
| `app` | `tudominio` | `HTTP` → `caddy:80` | Nada |
| `auth` | `tudominio` | `HTTP` → `caddy:80` | Nada |

Cloudflare crea solo los registros DNS (CNAME al túnel).

> Caddy sirve HTTP plano detrás del túnel: el certificado público lo pone Cloudflare.
> Dejar apagados *Always Use HTTPS* y *Bot Fight Mode*.

- `deploy/compose.production.yml` (override nuevo, sin tocar la Opción A):
  - servicio `cloudflared` (`cloudflare/cloudflared`, `tunnel run`, con
    `TUNNEL_TOKEN=${CLOUDFLARE_TUNNEL_TOKEN:?}`);
  - Caddy **sin puertos publicados** en el host (`ports: !reset []`): el único
    acceso es por el túnel.
  - Resolver cómo Caddy obtiene el certificado detrás del túnel (HTTP-01 a través
    del túnel o DNS-01 con un token de la API de Cloudflare) y verificarlo.
- `CLOUDFLARE_TUNNEL_TOKEN` en la plantilla del `.env` y en `generate-env.sh`
  (vacío; nunca se genera ni se commitea).
- Verificar que la consola de admin de Keycloak siga bloqueada: detrás del túnel
  todas las requests llegan desde la IP del contenedor `cloudflared`.
- Documentarlo en `docs/deployment.md`.

## Parte 3. Activarlo en la PC del runner

1. En `DEPLOY_DIR/deploy/.env` (el del runner, no el del repo):
   - `APP_DOMAIN=app.tudominio`
   - `AUTH_DOMAIN=auth.tudominio`
   - `CLOUDFLARE_TUNNEL_TOKEN=<token del paso 5>` (descomentar la línea)
   - `DEPLOY_COMPOSE_FILES=compose.yml,compose.production.yml`
   - `SMOKE_USE_CADDY_CA=false`
2. Variable del repo en GitHub (Settings → Secrets and variables → Actions → Variables):
   - `APP_DOMAIN=app.tudominio` (solo se usa para el link del environment)
3. Keycloak: el realm ya se importó con los dominios `*.localhost`. Hay que
   actualizar las redirect URIs y web origins del cliente desde la consola, o
   recrear la base `interwallets_keycloak` (ver `docs/deployment.md`).
4. La primera vez, `docker compose down` (sin `-v`) para salir de la red fija de
   `compose.local.yml`, y después un deploy (merge a `main` o *Run workflow*).
5. PC siempre prendida: desactivar la suspensión y hacer que Docker Desktop
   arranque al iniciar sesión.

## Verificación
- `https://app.tudominio` abre la web con candado válido desde el celular, con los datos móviles (fuera de la red de casa).
- El login redirige a `https://auth.tudominio` y vuelve logueado.
- `https://auth.tudominio/admin` responde 404 desde afuera.
- Desde afuera, la IP pública de casa no responde en los puertos 80 y 443 del router.
