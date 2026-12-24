# Despliegue público
**Version 1.11.0** · InterWallets · 2026-12-23

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Arquitectura de despliegue

**[SPEC]**
Toda la solución corre en una sola máquina virtual con Docker Compose. Caddy es el único contenedor que publica puertos (80 y 443), termina TLS con certificados de Let's Encrypt y reparte el tráfico por nombre de dominio.

```mermaid
flowchart LR
    user([Navegador]) -->|HTTPS app.dominio| caddy
    user -->|HTTPS auth.dominio| caddy
    subgraph vm[VM · red interna de Docker]
        caddy[Caddy<br/>TLS + cabeceras]
        caddy --> web[web · Next.js + BFF]
        caddy --> kc[Keycloak]
        web -->|Bearer JWT| gw[api-gateway]
        gw --> eureka[eureka-server]
        gw --> svc[consent · query · transfer<br/>integration · audit]
        svc --> sims[sim-a · sim-b · sim-c]
        svc --> pg[(PostgreSQL)]
        kc --> pg
        svc --> kafka[(Kafka)]
        gw --> redis[(Redis)]
    end
```

| Componente | Expuesto a Internet | Motivo |
| --- | --- | --- |
| `web` | Sí, en `APP_DOMAIN` | Interfaz y BFF. El navegador solo habla con este origen. |
| `keycloak` | Sí, en `AUTH_DOMAIN` | El login con authorization code + PKCE redirige al navegador a Keycloak. La consola `/admin` queda bloqueada salvo para `ADMIN_ALLOWED_CIDRS`. |
| `api-gateway` y servicios | No | El BFF llama al gateway por la red interna con el token del usuario. |
| PostgreSQL, Kafka, Redis, Eureka, simuladores | No | Infraestructura interna. |

**[NOTE]**
Como el navegador no llama nunca al gateway, no hace falta configurar CORS: todas las peticiones del front son del mismo origen. Dentro de la red interna cada servicio usa el mismo puerto que en el `compose.yml` local: gateway `8080`, consent `8082`, transfer `8083`, integration `8084`, query `8085`, audit `8086`, simuladores `9001`–`9003` con gestión en `9101`–`9103`. Ninguno se publica fuera de la VM. A diferencia del entorno local, los simuladores se levantan siempre, sin el perfil `sims`.

## 2. Decisiones

**[SPEC]**
| Decisión | Alternativa descartada | Motivo |
| --- | --- | --- |
| Una VM con Docker Compose | PaaS por servicio (Render, Railway, Fly.io) | Son diez JVM más Keycloak, Kafka, PostgreSQL y Redis, con descubrimiento por Eureka en una red común. En un PaaS cada servicio se factura aparte y la red interna es más difícil de reproducir. |
| Caddy como proxy inverso | Nginx con Certbot | HTTPS automático, renovación incluida y configuración corta. |
| Gateway sin exponer | Gateway público con CORS | Reduce la superficie de ataque y elimina la configuración de CORS. |
| Imágenes en GHCR | Compilar en el servidor | El servidor solo descarga imágenes probadas; el despliegue es repetible y se puede volver a una versión anterior por etiqueta `sha-<commit>`. |
| Secretos generados en el servidor | Secretos en GitHub | Los secretos de la aplicación nunca salen de la máquina destino. Con el runner, GitHub no guarda ningún secreto de despliegue; con SSH, solo la clave de despliegue. |
| Dos métodos de despliegue, elegidos con `DEPLOY_METHOD` | Un único método | `runner` (por defecto): runner self-hosted en la máquina destino, sin puertos de entrada ni claves; funciona en una PC detrás de NAT/CGNAT. `ssh`: un runner de GitHub entra por SSH a una VPS pública. Los dos ejecutan el mismo `deploy.sh`. |
| Cloudflare Tunnel en la PC del runner (`compose.production.yml`) | Abrir 80/443 en el router de casa | No abre puertos de entrada, funciona detrás de CGNAT y no expone la IP de la casa. El DNS apunta al túnel y no a una IP, así que mudar el stack a una VPS no cambia el dominio. Abrir puertos sigue disponible: es `compose.yml` solo. |
| Una sola imagen genérica para los servicios Spring | Un Dockerfile por servicio | `apps/backend/Dockerfile` recibe `SERVICE` y evita duplicar diez archivos. Compila todos los módulos en una etapa compartida, por eso el pipeline construye todas las imágenes en una sola ejecución de `docker buildx bake` y Gradle corre una vez. |
| Desplegar el backend real desde ya | Servidor de mocks (Prism, WireMock) | El esqueleto del backend arranca, responde a `/actuator/health` y valida JWT. Cada avance del backend se publica sin cambiar la infraestructura. |

**Endurecimiento aplicado en `deploy/compose.yml`:** contenedores sin capacidades (`cap_drop: ALL`, solo se agregan las imprescindibles), `no-new-privileges`, sistema de archivos de solo lectura en los servicios Spring, límites de memoria, rotación de logs, usuarios no root en las imágenes propias, cabeceras HSTS, `nosniff` y `X-Frame-Options`, y en el sitio de la app `Permissions-Policy`, COOP y CORP `same-origin`, COEP `require-corp`, y firewall con `ufw` que solo abre SSH, 80 y 443.

## 3. Requisitos del servidor

**[SPEC]**
- Ubuntu 24.04 LTS, 2 a 4 vCPU, **8 GB de RAM como mínimo** y 30 GB de disco.
- Una IP pública con los puertos 22, 80 y 443 abiertos en el firewall del proveedor.
- Un dominio propio o, sin dominio, nombres de [sslip.io](https://sslip.io): `app.203-0-113-10.sslip.io` resuelve a `203.0.113.10` y Let's Encrypt emite certificados para ese nombre.

**[?]**
Falta elegir el proveedor. Opciones evaluadas:

| Proveedor | Máquina | Coste aproximado | Observaciones |
| --- | --- | --- | --- |
| Oracle Cloud Always Free | Ampere A1, 4 OCPU y 24 GB | Gratis | ARM: definí la variable `IMAGE_PLATFORMS=linux/amd64,linux/arm64`. Hay que abrir 80/443 en la *Security List* de la VCN. La disponibilidad de instancias gratuitas varía por región. |
| Hetzner Cloud | CX32 (4 vCPU, 8 GB) o CAX21 ARM | Unos pocos euros al mes | Sencillo y estable. |
| Azure for Students / GitHub Student Pack | Créditos educativos | Gratis mientras duren los créditos | Revisar el saldo antes de la defensa. |

## 4. Preparar el servidor

**[SPEC]**
El workflow `Deploy` tiene dos métodos para llegar a la máquina destino. Elegilo con la variable `DEPLOY_METHOD` (sección 5):

| Método | `DEPLOY_METHOD` | Cuándo usarlo |
| --- | --- | --- |
| A. Runner self-hosted | `runner` (por defecto) | Una PC propia o cualquier máquina sin IP pública o detrás de CGNAT. Hoy, `deploy-runner`. |
| B. SSH | `ssh` | Una VPS con IP pública (Oracle, Hetzner, etc.) a la que GitHub puede entrar por SSH. |

En los dos casos, en la máquina destino corre el mismo `deploy/scripts/deploy.sh` sobre `~/interwallets/deploy`, con el `.env` creado a mano una sola vez (paso común al final de esta sección).

### 4.A Runner self-hosted

El runner consulta a GitHub si hay trabajos pendientes mediante una conexión saliente, así que no hace falta SSH ni abrir puertos de entrada.

1. **Runner.** Registralo en Settings → Actions → Runners con las etiquetas `self-hosted`, `Windows` y `X64`. Si lo instalás como servicio, configuralo para que corra con **tu usuario de Windows**: la cuenta por defecto (`NETWORK SERVICE`) no tiene acceso a Docker Desktop.
2. **Requisitos de la máquina:** Docker Desktop abierto, Git for Windows (el job usa `bash`, `curl` y `tar` de Git Bash) y los puertos 80 y 443 libres. Para comprobarlo, ejecutá el workflow `Runner check` (`.github/workflows/runner-check.yml`).

**[BUG]**
En Windows, `shell: bash` puede resolver a `C:\Windows\System32\bash.exe`, el lanzador de WSL, porque System32 está antes que Git en el `PATH`. El paso falla con `wsl: Failed to translate ...` y `/bin/bash: C:Users...sh: No such file or directory`. Los jobs del runner empiezan con el paso *Use Git Bash (Windows)*: busca Git Bash a partir de `git.exe` (funciona aunque Git no esté en `C:\Program Files`) y lo antepone en `GITHUB_PATH` para los pasos siguientes.
3. **Carpeta de despliegue.** El pipeline copia `deploy/` y `apps/backend/docker/` a una carpeta fija en cada despliegue. Por defecto es `$HOME/interwallets`; se puede cambiar con la variable `DEPLOY_DIR`.

### 4.B SSH a una VPS

1. Creá la VM con tu clave SSH y conectate como el usuario de despliegue.
2. Copiá `deploy/scripts/bootstrap-vm.sh` al servidor y ejecutalo una vez. Instala Docker, configura `ufw`, `fail2ban`, las actualizaciones automáticas de seguridad y 4 GB de swap.

```bash
sudo DEPLOY_USER="$USER" bash bootstrap-vm.sh
exit   # volvé a entrar para usar docker sin sudo
```

3. Generá una clave SSH exclusiva para GitHub Actions y autorizala en el servidor.

```bash
ssh-keygen -t ed25519 -f interwallets-deploy -N "" -C "github-actions"
cat interwallets-deploy.pub >> ~/.ssh/authorized_keys
ssh-keyscan -t ed25519 <ip-del-servidor>   # contenido para DEPLOY_KNOWN_HOSTS
```

El pipeline sube `deploy/` y `apps/backend/docker/` a `~/interwallets/` en cada despliegue.

### 4.C Paso común: crear el `.env`

Para la VPS y la máquina detrás del túnel, después de completar los dominios ejecutá `bash scripts/provision-tls.sh` desde `deploy/` una sola vez. Consultá la [guía de TLS interno](implementation/internal-tls.md) para la renovación y la puesta en servicio. El perfil `compose.local.yml` de desarrollo mantiene su CA de prueba.

Se hace una sola vez en la máquina destino (en Windows, desde Git Bash):

```bash
mkdir -p ~/interwallets && cd ~/interwallets
git -C /ruta/al/repo archive HEAD deploy apps/backend/docker | tar -x
cd deploy
./scripts/generate-env.sh
```

Editá `~/interwallets/deploy/.env`:

| Variable | VPS con dominio | PC con `*.localhost` (prueba del pipeline) |
| --- | --- | --- |
| `APP_DOMAIN` / `AUTH_DOMAIN` | `app.<dominio>` / `auth.<dominio>` | `app.localhost` / `auth.localhost` |
| `IMAGE_REGISTRY` | `ghcr.io/tfe-interwallets` | `ghcr.io/tfe-interwallets` |
| `DEPLOY_COMPOSE_FILES` | `compose.yml` | `compose.yml,compose.local.yml` (comas, sin espacios) |
| `DEPLOY_PROJECT_NAME` | `interwallets` | `interwallets-deploy` (el stack de desarrollo ya se llama `interwallets`) |
| `SMOKE_USE_CADDY_CA` | `false` | `true` (el smoke test confía en la CA local de Caddy) |

### 4.D Acceso público con Cloudflare Tunnel

**[SPEC]**
Para publicar desde una máquina sin IP pública, `cloudflared` mantiene una conexión saliente con Cloudflare. Cloudflare termina el HTTPS público y el conector abre una conexión HTTPS al origen. Antes del primer despliegue prepará los [certificados internos](implementation/internal-tls.md) en la máquina destino.

1. **Dominio en Cloudflare.** El dominio tiene que figurar como *Active* en la cuenta. En SSL/TLS → Overview, modo **Full (strict)**. Dejá **apagado** *Always Use HTTPS*: la redirección a HTTPS la hace Caddy con 308, como espera el smoke test.
2. **Túnel.** Zero Trust → Networks → Tunnels → *Create a tunnel* → Cloudflared. Copiá solo el token (lo que sigue a `--token`). No ejecutes el comando que muestra: el contenedor lo levanta Compose.
3. Para ambos hostnames, configurá servicio HTTPS a `caddy:443`, `originServerName=caddy`, `caPool=/run/ca.crt` y `noTLSVerify=false`. Conservá el Host original. Consultá los [parámetros de origen de Cloudflare](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/origin-parameters/).
4. **`.env` de la máquina destino:**

| Variable | Valor |
| --- | --- |
| `APP_DOMAIN` / `AUTH_DOMAIN` | `app.<dominio>` / `auth.<dominio>` |
| `DEPLOY_COMPOSE_FILES` | `compose.yml,compose.production.yml` |
| `SMOKE_USE_CADDY_CA` | `false` |
| `CLOUDFLARE_TUNNEL_TOKEN` | El token del paso 2 (descomentá la línea) |

5. Si la máquina venía usando `compose.local.yml`, ejecutá una vez `docker compose down` (sin `-v`) para recrear la red sin la subred fija. Actualizá las redirect URIs del cliente de Keycloak (ver la sección 9) y desplegá.

**[SPEC]**
Qué cambia `compose.production.yml` sobre `compose.yml`:
- Caddy no publica puertos en el host y usa `Caddyfile.tunnel`, con certificado del origen y verificación de web y Keycloak por HTTPS.
- Se quita el alias de red `AUTH_DOMAIN` de Caddy. La web y los servicios resuelven `AUTH_DOMAIN` por DNS público y llegan a Keycloak a través de Cloudflare, con su certificado público.
- La consola `/admin` se filtra por `client_ip` (la IP del visitante que informa `Cf-Connecting-IP`), porque todas las conexiones llegan desde `cloudflared`.
- Agrega el servicio `cloudflared`, sin puertos y con el mismo endurecimiento que el resto.

**[NOTE]**
Para mudar el stack a una VPS se lleva el mismo `.env` (dominios y token). No hay que tocar el DNS. Apagá antes el stack de la PC: si dos máquinas corren `cloudflared` con el mismo token, Cloudflare reparte las visitas entre las dos.

**[BUG]**
Si el login falla con `fetch failed` o los servicios no consiguen el JWKS, revisá que *Bot Fight Mode* esté apagado en Cloudflare (Security → Bots). Detrás del túnel, la web y los servicios llaman a `https://AUTH_DOMAIN` desde la propia máquina, y un desafío de bots corta esas llamadas.

**[NOTE]**
Una VPS también puede usar el método A: después de `bootstrap-vm.sh`, instalá el runner con las etiquetas que correspondan (por ejemplo `Linux`) y definí `DEPLOY_RUNS_ON` (sección 5). Así no hace falta abrir el puerto 22 a GitHub.

**[NOTE]**
`generate-env.sh` crea `.env` con permisos `600` y no lo sobrescribe nunca. Si se pierde, PostgreSQL y Keycloak conservan las contraseñas viejas en sus volúmenes: guardá una copia del archivo en un gestor de contraseñas del equipo.

## 5. Configurar GitHub

**[SPEC]**
En **Settings → Environments** creá el entorno `staging` y cargá estos valores. Para el acceso con Cloudflare Tunnel (sección 4.D), creá además el entorno `Production-cloudflare` con `APP_DOMAIN` y `AUTH_DOMAIN` del dominio real.

| Tipo | Nombre | Método | Valor |
| --- | --- | --- | --- |
| Variable | `APP_DOMAIN` | Ambos | Igual que en `deploy/.env`. |
| Variable | `AUTH_DOMAIN` | Ambos | Igual que en `deploy/.env`. |
| Variable | `DEPLOY_HOST` | SSH | IP o nombre del servidor. |
| Variable | `DEPLOY_USER` | SSH | Usuario de despliegue. |
| Secreto | `DEPLOY_SSH_KEY` | SSH | Contenido de la clave privada `interwallets-deploy`. |
| Secreto | `DEPLOY_KNOWN_HOSTS` | SSH | Salida de `ssh-keyscan`. Evita aceptar a ciegas la huella del servidor. |

En **Settings → Secrets and variables → Actions → Variables** del repositorio:

| Variable | Obligatoria | Valor |
| --- | --- | --- |
| `DEPLOY_ENABLED` | Sí | `true` cuando la máquina destino esté lista. |
| `DEPLOY_METHOD` | No | `runner` (por defecto) o `ssh`. |
| `DEPLOY_ENVIRONMENT` | No | Runner: entorno de GitHub del deploy. `Production-cloudflare` (por defecto, dominio real con el túnel) o `staging` (`*.localhost`). Tiene que coincidir con el `deploy/.env` del runner, que es el que usa `deploy.sh`. |
| `DEPLOY_DIR` | No | Runner: carpeta de despliegue. Por defecto, `$HOME/interwallets`. |
| `DEPLOY_RUNS_ON` | No | Runner: etiquetas como lista JSON. Por defecto, `["self-hosted", "Windows", "X64"]`. |
| `IMAGE_PLATFORMS` | No | `linux/amd64,linux/arm64` si la máquina destino es ARM. |

En los dos métodos, la máquina destino descarga las imágenes con el token temporal del propio job (`GITHUB_TOKEN`), que vence al terminar, y el job cierra la sesión de GHCR al final. Con el runner no hace falta ningún secreto.

**[NOTE]**
Mientras `DEPLOY_ENABLED` no exista, el workflow `Deploy` solo publica las imágenes.

**[NOTE]**
Si el repositorio es público, en Settings → Actions → General exigí aprobación para los workflows de PRs de forks. Ningún workflow corre en el runner por `pull_request`, pero un runner en una máquina propia no debería ejecutar código ajeno.

## 6. Pipeline de CI/CD

**[SPEC]**
| Workflow | Disparador | Qué hace |
| --- | --- | --- |
| `Gitleaks` (`.github/workflows/secrets-scan.yml`, en `main`) | Según su propia configuración | Busca secretos en el repositorio. |
| `CI` (`.github/workflows/ci.yml`) | PR a `main`, ejecución manual o llamado desde `Deploy` | Corre los tests del backend con `./gradlew test` (Java 25, Testcontainers sobre el Docker del runner). Si fallan, sube los reportes de Gradle como artifact. |
| `Deploy` (`.github/workflows/deploy.yml`) | Push a `main` o ejecución manual | Primero corre `CI` (job `tests`). Solo si los tests pasan construye las once imágenes que declara `deploy/compose.yml` con un solo `docker buildx bake` y las publica en `ghcr.io/<owner>/interwallets-<app>` con las etiquetas `sha-<commit>` y `main`. Después, antes de desplegar, comprueba la máquina destino (ver abajo) y despliega según `DEPLOY_METHOD`. Con `runner`, el job `deploy` corre en el runner self-hosted: copia `deploy/` a `DEPLOY_DIR`, inicia sesión en GHCR con el token del job y ejecuta `deploy.sh` (pull, `up --wait` y smoke test). Con `ssh`, el job `deploy-ssh` sube `deploy/` al servidor por SSH, ejecuta ahí `deploy.sh` y repite el smoke test desde fuera. |
| `Runner check` (`.github/workflows/runner-check.yml`) | Ejecución manual | Verifica que el runner self-hosted recibe trabajos y tiene `bash`, Docker, Compose, `curl` y `tar`, y si los puertos 80 y 443 están libres. |

**[SPEC]**
Antes de desplegar, `Deploy` comprueba que la máquina destino responda y que Docker y Compose funcionen. Si falla, no despliega (las imágenes ya quedan publicadas).

| Método | Jobs | Si la máquina no responde |
| --- | --- | --- |
| `runner` | `preflight-runner` corre en el runner; `runner-watchdog` corre en GitHub y lo vigila | Si el runner no toma el chequeo en 180 s, el vigilante cancela la ejecución y deja el error en el resumen. La ejecución queda como *cancelled*. |
| `ssh` | `preflight-ssh` se conecta por SSH | El job falla. |

**[NOTE]**
El vigilante evita que el job quede en cola hasta 24 h con el runner apagado. Solo usa el token del job (`actions: write`), sin token personal. Un runner ocupado con otro trabajo durante más de 180 s se trata igual que uno apagado.

**[?]**
Falta el análisis estático con Sonar. `CI` corre los tests del backend pero todavía no el lint, el typecheck ni los tests del frontend. La rama `chore/deployment-setup` tiene un `ci.yml` de referencia que también valida la configuración de despliegue (ShellCheck, `compose config` y `caddy validate`).

Para volver a una versión anterior, ejecutá en el servidor:

```bash
IMAGE_TAG=sha-1a2b3c4 ~/interwallets/deploy/scripts/deploy.sh
```

**[BUG]**
`docker buildx bake` falló con `Your build is requesting privileges ... Read access to path ..` y `ERROR: additional privileges requested`. Bake conserva el `context: ..` de `deploy/compose.yml` tal cual y lo resuelve desde el directorio donde se ejecuta, no desde la carpeta del compose. Ejecutado desde la raíz del repo, `..` apuntaba a la carpeta superior al repositorio: aun agregando el permiso, fallaba con `cannot find ..\apps`. El paso *Build and push* ahora corre con `working-directory: deploy`, donde `..` es la raíz del repo, y autoriza esa lectura con `--allow=fs.read=..`. Para comprobarlo sin construir: desde `deploy/`, ejecutá `docker buildx bake --allow=fs.read=.. --file compose.yml --call=check`.

**[BUG]**
`deploy/scripts/generate-env.sh: Permission denied` (exit code 126) en el runner. En Windows, Git no registra el permiso de ejecución (`core.fileMode=false`), así que los scripts se commitearon como `100644`. Se corrigió con `git update-index --chmod=+x deploy/scripts/*.sh`, que los deja en `100755`. Repetí ese comando cada vez que agregues un `.sh` desde Windows y verificá con `git ls-files -s deploy/scripts/` antes de commitear: el cambio de modo no se ve en el diff de contenido y se pierde fácil (por ejemplo, al guardar los cambios en un stash). Los finales de línea no son problema: `.gitattributes` fuerza LF.

## 7. Verificar el despliegue

**[SPEC]**
`deploy.sh` espera a que todos los contenedores estén `healthy` y ejecuta `smoke-test.sh`, que comprueba:

| Chequeo | Resultado esperado |
| --- | --- |
| `GET https://APP_DOMAIN/login` | 200 |
| `GET http://APP_DOMAIN/login` | 308 hacia HTTPS |
| Cabecera `Strict-Transport-Security` | Presente |
| `GET /api/bff/accounts` sin sesión | 401 |
| `GET /api/bff/<ruta desconocida>` | 404 |
| `issuer` del discovery de Keycloak | Igual a `https://AUTH_DOMAIN/realms/interwallets` |
| JWKS de Keycloak | 200 |
| `GET https://AUTH_DOMAIN/admin/` | 404 desde fuera de `ADMIN_ALLOWED_CIDRS` |

También se puede ejecutar desde cualquier equipo con `curl`:

```bash
deploy/scripts/smoke-test.sh https://app.dominio https://auth.dominio
```

## 8. Probar el stack en local

**[SPEC]**
Con Docker Desktop podés construir y levantar el mismo stack con dominios `*.localhost`. Caddy usa su CA interna, así que el navegador muestra una advertencia de certificado.

```bash
cd deploy
./scripts/generate-env.sh
# En .env: APP_DOMAIN=app.localhost, AUTH_DOMAIN=auth.localhost, IMAGE_REGISTRY=local, IMAGE_TAG=dev
docker compose build
docker compose -f compose.yml -f compose.local.yml up -d --wait
docker compose -f compose.yml -f compose.local.yml ps
docker compose -f compose.yml -f compose.local.yml down -v   # borra también los volúmenes
```

**[BUG]**
Sin `compose.local.yml`, el login falla con `/api/auth/error?error=Configuration` y la web registra `[auth][error] TypeError: fetch failed`. Para los dominios `*.localhost`, Caddy firma los certificados con su CA interna, y del lado del servidor ni Node (web) ni Java (servicios) confían en ella (`UNABLE_TO_GET_ISSUER_CERT_LOCALLY`). El DNS no es el problema: `auth.localhost` resuelve a Caddy por el alias de red. Por eso no hace falta tocar `hosts` ni ejecutar `ipconfig /flushdns`; eso solo aplica al compose de desarrollo, con `http://keycloak:8180`.

**[BUG]**
Sin `compose.local.yml`, después del login todas las llamadas al BFF devuelven 502 y el gateway registra `Connection refused: localhost/127.0.0.1:443` al resolver el issuer. El resolver de Netty que usa el gateway reactivo manda todo `*.localhost` a loopback e ignora el alias de red de Caddy. El override fija la IP de Caddy (`172.30.250.10`) y agrega `AUTH_DOMAIN` al `/etc/hosts` de los servicios Java (`extra_hosts`), que tiene prioridad sobre esa regla. La primera vez hay que hacer `down` (sin `-v`) para que se recree la red con la subred fija.

**[SPEC]**
`compose.local.yml` agrega un job `truststore` que espera la CA raíz de Caddy y la publica en un volumen. La web la usa con `NODE_EXTRA_CA_CERTS` y los servicios que validan tokens con un `cacerts` que la incluye (`-Djavax.net.ssl.trustStore`). Nunca se usa en la VPS: ahí Let's Encrypt emite certificados de confianza pública.

## 9. Operación

**[SPEC]**
| Tarea | Comando en `~/interwallets/deploy` |
| --- | --- |
| Estado | `docker compose ps` |
| Logs de un servicio | `docker compose logs -f --tail 100 api-gateway` |
| Reiniciar un servicio | `docker compose restart consent-service` |
| Copia de las bases | `docker compose exec postgres pg_dumpall -U postgres \| gzip > backup-$(date +%F).sql.gz` |
| Reiniciar los datos de los simuladores con TLS interno | `docker compose exec sim-a curl --cacert /run/ca.crt -fsS -X POST "https://sim-a:9101/sim-admin?resetData=true" -H "Content-Type: application/json"`. Para Sim-B usá `sim-b` y el puerto `9102`. El plano de administración permanece en la red interna. |
| Forzar un dato antiguo | Igual, con `staleData=true` (y `staleData=false` para volver) |
| Abrir la consola de Keycloak | Agregá tu IP pública a `ADMIN_ALLOWED_CIDRS` y aplicá la configuración completa de despliegue, incluidas las capas TLS. Quitala al terminar y volvé a aplicar la configuración. |

**[NOTE]**
Las semillas de los simuladores tienen fechas relativas a la carga (Integración 3, `V3__relative_seed_dates.sql`). En el primer deploy con esa migración, Flyway fecha los datos al arrancar. Después envejecen: pasadas 24 h, Saldos los marca como «Dato antiguo» hasta que se ejecute `resetData`. Los cambios de código llegan al servidor recién cuando el workflow `Deploy` publica las imágenes nuevas (push a `main`).

**[BUG]**
Keycloak importa el realm solo si todavía no existe. Si cambiás `realm-interwallets.json` o los dominios después del primer arranque, el cambio no se aplica: editá el cliente desde la consola o recreá Keycloak borrando su base (`DROP DATABASE interwallets_keycloak` y volver a crearla con el dueño `keycloak`).

## 10. Cuando el backend esté completo

**[SPEC]**
1. Confirmá que `CI` pasa en `main` con los tests de todos los servicios.
2. Si algún servicio necesita variables nuevas, agregalas en `deploy/compose.yml` y, si son secretas, en `deploy/.env.example` vacías.
3. Si se activan consumidores de Kafka, definí `KAFKA_FUNCTIONS` en `deploy/.env`.
4. Integrá a `main`: el pipeline publica y despliega en `staging`.
5. Ejecutá las pruebas end-to-end contra `https://APP_DOMAIN` con los usuarios de prueba de Keycloak.
6. Etiquetá la versión evaluada (`v1.0.0`) según el [flujo de Git](git-workflow.md) y desplegá esa etiqueta.

**[?]**
Pendiente de decidir con el equipo:
- Si la defensa usa un entorno separado de `staging` o el mismo.
- Si Kafka necesita persistencia. Hoy su log es efímero, igual que en el compose local.
- Si `ms-queries` sigue siendo necesario. El stack público no lo incluye porque `query-service` cubre las consultas.

## 11. Material para la memoria

**[NOTE]**
- El diagrama de la sección 1 describe la arquitectura de despliegue.
- La tabla de la sección 2 justifica la plataforma y la seguridad.
- Capturas sugeridas para los anexos: ejecución verde de `CI` y `Deploy`, paquetes en GHCR, `docker compose ps` con todo `healthy`, salida de `smoke-test.sh`, candado HTTPS del navegador y `ufw status`.

## 12. Historial de cambios

**[NOTE]**
- 1.11.0 · COEP `require-corp` en el sitio de la app.
- 1.10.0 · HTTPS en origen y en la red interna, certificados por servicio y operación del túnel.
- 1.9.0 · El job del runner toma el entorno de GitHub de `DEPLOY_ENVIRONMENT` (`Production-cloudflare` por defecto o `staging`), con sus propios `APP_DOMAIN` y `AUTH_DOMAIN`.
- 1.8.0 · Acceso público con Cloudflare Tunnel (`compose.production.yml`, `Caddyfile.tunnel`, sección 4.D), sin abrir puertos en la PC del runner. `compose.yml` solo sigue publicando 80/443 con Let's Encrypt.
- 1.7.0 · `Deploy` comprueba la máquina destino antes de desplegar (`preflight-runner` con `runner-watchdog`, o `preflight-ssh`).
- 1.6.0 · `resetData` con `Content-Type: application/json`, que Actuator exige.
- 1.5.0 · Operación: reiniciar los simuladores y forzar un dato antiguo en el servidor; nota sobre las semillas relativas.
- 1.4.0 · Workflow `CI` con los tests del backend en cada PR a `main`. `Deploy` lo usa como compuerta antes de construir las imágenes.
- 1.3.0 · Deploy con runner self-hosted (`DEPLOY_METHOD=runner`, por defecto). El deploy por SSH se conserva como alternativa para una VPS (`DEPLOY_METHOD=ssh`). `deploy.sh` acepta `DEPLOY_COMPOSE_FILES`, `DEPLOY_PROJECT_NAME` y `SMOKE_USE_CADDY_CA`, y el smoke test puede confiar en la CA local de Caddy (`SMOKE_CA_FILE`, con `--ssl-no-revoke` para el curl de Windows). Workflow `Runner check`. Los jobs del runner usan Git Bash explícitamente: en Windows, `bash` resolvía al lanzador de WSL.
- 1.2.0 · Primeras ejecuciones del workflow: scripts marcados como ejecutables y `buildx bake` ejecutado desde `deploy/` con `--allow=fs.read=..`.
- 1.1.0 · Adaptado a `feat/deploy-initial-setup`: puertos nativos de cada servicio, `SERVICE=sim-a` en lugar de `simulators/sim-a`, `JAVA_TOOL_OPTIONS` en el compose y build único con `buildx bake`. El `ci.yml` de referencia no se incorporó. `compose.local.yml` permite el login en la prueba local con `*.localhost`.
- 1.0.0 · Stack público con Docker Compose y Caddy, imágenes en GHCR, pipelines de CI/CD y smoke tests.
