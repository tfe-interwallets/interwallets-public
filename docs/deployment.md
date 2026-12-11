# Despliegue público
**Version 1.2.0** · InterWallets · 2026-12-10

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
| Secretos generados en el servidor | Secretos en GitHub | Los secretos de la aplicación nunca salen de la VM. GitHub solo guarda la clave SSH de despliegue. |
| Una sola imagen genérica para los servicios Spring | Un Dockerfile por servicio | `apps/backend/Dockerfile` recibe `SERVICE` y evita duplicar diez archivos. Compila todos los módulos en una etapa compartida, por eso el pipeline construye todas las imágenes en una sola ejecución de `docker buildx bake` y Gradle corre una vez. |
| Desplegar el backend real desde ya | Servidor de mocks (Prism, WireMock) | El esqueleto del backend arranca, responde a `/actuator/health` y valida JWT. Cada avance del backend se publica sin cambiar la infraestructura. |

**Endurecimiento aplicado en `deploy/compose.yml`:** contenedores sin capacidades (`cap_drop: ALL`, solo se agregan las imprescindibles), `no-new-privileges`, sistema de archivos de solo lectura en los servicios Spring, límites de memoria, rotación de logs, usuarios no root en las imágenes propias, cabeceras HSTS, `nosniff` y `X-Frame-Options`, y firewall con `ufw` que solo abre SSH, 80 y 443.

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
1. Creá la VM con tu clave SSH y conectate como el usuario de despliegue.
2. Copiá `deploy/scripts/bootstrap-vm.sh` al servidor y ejecutalo una vez. Instala Docker, configura `ufw`, `fail2ban`, las actualizaciones automáticas de seguridad y 4 GB de swap.

```bash
sudo DEPLOY_USER="$USER" bash bootstrap-vm.sh
exit   # volvé a entrar para usar docker sin sudo
```

3. Copiá la carpeta `deploy/` y `apps/backend/docker/` a `~/interwallets/` (el pipeline lo hace en cada despliegue) y generá los secretos.

```bash
cd ~/interwallets/deploy
./scripts/generate-env.sh
nano .env   # APP_DOMAIN, AUTH_DOMAIN e IMAGE_REGISTRY
```

4. Generá una clave SSH exclusiva para GitHub Actions y autorizala en el servidor.

```bash
ssh-keygen -t ed25519 -f interwallets-deploy -N "" -C "github-actions"
cat interwallets-deploy.pub >> ~/.ssh/authorized_keys
ssh-keyscan -t ed25519 <ip-del-servidor>   # contenido para DEPLOY_KNOWN_HOSTS
```

**[NOTE]**
`generate-env.sh` crea `.env` con permisos `600` y no lo sobrescribe nunca. Si se pierde, PostgreSQL y Keycloak conservan las contraseñas viejas en sus volúmenes: guardá una copia del archivo en un gestor de contraseñas del equipo.

## 5. Configurar GitHub

**[SPEC]**
En **Settings → Environments** creá el entorno `staging` y cargá estos valores.

| Tipo | Nombre | Valor |
| --- | --- | --- |
| Secreto | `DEPLOY_SSH_KEY` | Contenido de la clave privada `interwallets-deploy`. |
| Secreto | `DEPLOY_KNOWN_HOSTS` | Salida de `ssh-keyscan`. Evita aceptar a ciegas la huella del servidor. |
| Variable | `DEPLOY_HOST` | IP o nombre del servidor. |
| Variable | `DEPLOY_USER` | Usuario de despliegue. |
| Variable | `APP_DOMAIN` | Igual que en `deploy/.env`. |
| Variable | `AUTH_DOMAIN` | Igual que en `deploy/.env`. |

En **Settings → Secrets and variables → Actions → Variables** del repositorio definí `DEPLOY_ENABLED=true` cuando el servidor esté listo. Si la VM es ARM, agregá `IMAGE_PLATFORMS=linux/amd64,linux/arm64`.

**[NOTE]**
Mientras `DEPLOY_ENABLED` no exista, el workflow `Deploy` solo publica las imágenes. El servidor descarga las imágenes con el token temporal del propio job, que vence al terminar, así que no queda ninguna credencial de larga duración en la VM.

## 6. Pipeline de CI/CD

**[SPEC]**
| Workflow | Disparador | Qué hace |
| --- | --- | --- |
| `Gitleaks` (`.github/workflows/secrets-scan.yml`, en `main`) | Según su propia configuración | Busca secretos en el repositorio. |
| `Deploy` (`.github/workflows/deploy.yml`) | Push a `main` o ejecución manual | Construye las once imágenes que declara `deploy/compose.yml` con un solo `docker buildx bake` y las publica en `ghcr.io/<owner>/interwallets-<app>` con las etiquetas `sha-<commit>` y `main`. Después sube `deploy/` al servidor, ejecuta `deploy.sh` (pull, `up --wait` y smoke test) y repite el smoke test desde fuera. |

**[?]**
Falta el análisis estático con Sonar. No hay un workflow de CI que corra lint y tests en cada PR. La rama `chore/deployment-setup` tiene un `ci.yml` de referencia que también valida la configuración de despliegue (ShellCheck, `compose config` y `caddy validate`).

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
| Abrir la consola de Keycloak | Agregá tu IP pública a `ADMIN_ALLOWED_CIDRS` (por ejemplo `181.0.0.10/32`) y ejecutá `docker compose up -d caddy`. Quitala al terminar. |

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
- 1.2.0 · Primeras ejecuciones del workflow: scripts marcados como ejecutables y `buildx bake` ejecutado desde `deploy/` con `--allow=fs.read=..`.
- 1.1.0 · Adaptado a `feat/deploy-initial-setup`: puertos nativos de cada servicio, `SERVICE=sim-a` en lugar de `simulators/sim-a`, `JAVA_TOOL_OPTIONS` en el compose y build único con `buildx bake`. El `ci.yml` de referencia no se incorporó. `compose.local.yml` permite el login en la prueba local con `*.localhost`.
- 1.0.0 · Stack público con Docker Compose y Caddy, imágenes en GHCR, pipelines de CI/CD y smoke tests.
