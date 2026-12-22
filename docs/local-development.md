# Desarrollo local
**Version 1.10.0** · InterWallets · 2026-12-21

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Configurar el entorno

**[SPEC]**
Ejecutá los comandos desde la raíz del repositorio. Si todavía no tenés un `.env`, copiá [la plantilla](../.env.template).

En PowerShell, ejecutá este comando.

```powershell
Copy-Item .env.template .env
```

En Bash, ejecutá este comando.

```bash
cp .env.template .env
```

| Variable | Puerto en tu máquina | Valor predeterminado |
| --- | --- | --- |
| `WEB_PORT` | Interfaz web | `3000` |

Editá ese valor si el puerto está ocupado. Git ignora el archivo `.env` local.

Antes del primer arranque de Consentimientos, Consultas y Transferencias, completá `CONSENT_REFERENCE_KEY`, `QUERY_MOVEMENT_KEY` y `TRANSFER_REFERENCE_KEY` con tres valores aleatorios independientes de 32 bytes en hexadecimal. Generá cada valor una sola vez con `openssl rand -hex 32` en una terminal privada. Para Gradle directo exportá la clave del servicio en su entorno. Conservá las claves mientras conserves la base. Consultá la [guía de migración de referencias](implementation/reference-protection.md) antes de actualizar una instalación existente.

## 2. Levantar el proyecto en terminales

**[SPEC]**
- Usá Node.js 24, pnpm 10.33.3 y JDK 25. El repositorio también admite Node.js 26.
- Asegurate de que el JDK esté en `JAVA_HOME` o en el `PATH`.
- La primera instalación necesita acceso a los registros de dependencias y a la distribución del Gradle Wrapper.

Verificá las versiones e instalá las dependencias.

```text
node --version
pnpm --version
java -version
pnpm install --frozen-lockfile
```

Comprobá que Nx reconozca las aplicaciones y los módulos Gradle.

```text
pnpm exec nx show projects
```

Abrí una terminal para Next.js.

```text
pnpm dev:web
```

Con la web en marcha, podés probar el ingreso y los errores simulados desde el navegador. [Cuentas temporales de Acceso](temporal/access-test-accounts.md) · [Pruebas con Playwright CLI y agentes](ai/playwright-cli.md)

Presioná `Ctrl+C` para detener la aplicación.

**[NOTE]**
Nx lee el `.env` de la raíz. Next.js recibe `PORT` a partir de `WEB_PORT`.

## 3. Levantar el backend

**[SPEC]**
El backend de `apps/backend` usa el Gradle Wrapper de la raíz. Primero levantá la infraestructura y Eureka; después, cada servicio en su propia terminal.

```text
cd apps/backend
Copy-Item .env.example .env
docker compose up -d postgres keycloak kafka redis eureka-server
```

Volvé a la raíz y arrancá los servicios con los atajos de pnpm.

```text
pnpm dev:consent
pnpm dev:query
pnpm dev:transfer
pnpm dev:integration
pnpm dev:audit
pnpm dev:sim-a
pnpm dev:sim-b
pnpm dev:sim-c
pnpm dev:gateway
```

También podés ejecutar cualquier módulo directamente con Nx o Gradle.

```text
pnpm exec nx bootRun :backend:consent-service
.\gradlew.bat :backend:consent-service:bootRun
```

La arquitectura, los puertos, la seguridad y los tests del backend están documentados en [apps/backend/README.md](../apps/backend/README.md).

## 4. Levantar el proyecto con Docker Compose

**[SPEC]**
Usá Docker con contenedores Linux y el plugin de Compose. La primera compilación descarga las imágenes base y compila todos los servicios Java; tarda varios minutos.

El compose raíz levanta el sistema completo: infraestructura (PostgreSQL, Keycloak, Kafka, Redis), `eureka-server`, `api-gateway`, los servicios de negocio y la web.

```text
docker info
docker compose version
docker compose config --quiet
docker compose up --build --wait
docker compose ps
```

Los simuladores `sim-a`, `sim-b` y `sim-c` son opcionales y están en el perfil `sims`. Para incluirlos, usá este comando.

```text
docker compose --profile sims up --build --wait
```

**Lecturas reales (Integración 3).** Billeteras, Saldos y Movimientos leen datos reales: consent-service, query-service, integration-service y los simuladores `sim-a` y `sim-b`. Sin el perfil `sims`, la web carga, pero los proveedores vinculados aparecen como «Sin respuesta» y sus importes como «Desconocido». Los mocks en memoria quedan detrás de dos variables:

| Variable | Valor por defecto | Con `true` |
| --- | --- | --- |
| `CONSENT_MOCK_ENABLED` | `false` | Vuelve a exponer el mock de `/api/consents/wallets` (Integración 1) |
| `QUERY_MOCK_ENABLED` | `false` | query-service responde datos en memoria, sin consent-service ni integration-service |

**Antes de una demo o una sesión, reiniciá los datos de los simuladores.** Las fechas de las semillas son relativas al momento de carga: los saldos quedan con 5 minutos de antigüedad y los movimientos, en los días anteriores. Pasadas 24 h sin reiniciar, Saldos los marca como «Dato antiguo».

```text
curl -X POST "http://localhost:9101/sim-admin?resetData=true" -H "Content-Type: application/json"
curl -X POST "http://localhost:9102/sim-admin?resetData=true" -H "Content-Type: application/json"
```

**Las llamadas `POST` a `/sim-admin` llevan `-H "Content-Type: application/json"`.** Es un endpoint de Actuator: sin ese encabezado responde 415. Los parámetros pueden ir en la URL o en un cuerpo JSON (`-d '{"resetData":true}'`), y cada uno es opcional.

Para mostrar un dato antiguo a propósito, usá `staleData=true` en el simulador que quieras (por ejemplo, `curl -X POST "http://localhost:9102/sim-admin?staleData=true" -H "Content-Type: application/json"`; se desactiva con `staleData=false`).

**Los cambios de código no se ven hasta reconstruir la imagen.** Compose levanta las versiones compiladas: después de editar un servicio, volvé a construir su imagen con `--build`. Las migraciones Flyway nuevas se aplican solas al arrancar sobre la base que ya existe; no hace falta `down -v`. Excepción: si la base se migró desde otra rama con una versión que choca (por ejemplo, la V3 de `integration/balances` en sim-a y sim-b), el simulador no arranca con «Migration checksum mismatch for migration version 3». Como los datos son sintéticos, se borra esa fila del historial y se reinician los datos:

```text
docker exec interwallets-postgres psql -U postgres -d interwallets_sim_a -c "delete from flyway_schema_history where version='3'"
docker exec interwallets-postgres psql -U postgres -d interwallets_sim_b -c "delete from flyway_schema_history where version='3'"
docker compose --profile sims up --wait -d sim-a sim-b
```

Después, `resetData` en los dos simuladores (arriba). El último cambio de cada servicio de Integración 3:

| Servicio | Último cambio | Qué se ve |
| --- | --- | --- |
| `web` | Día de Buenos Aires en el filtro por fecha y en la lista por días | Un movimiento de las 22:00 queda en su día |
| `query-service` | Orden de movimientos por instante (`MovementOrder`) | Orden estable dentro del mismo segundo |
| `sim-a`, `sim-b` | Semillas con fechas relativas (`V3__relative_seed_dates.sql`, `sim-reset.sql`) | Saldos frescos tras `resetData`; filtros de 7 y 30 días con datos |
| `consent-service`, `integration-service` | Sin cambios después de la prueba de punta a punta | — |

Con la base de un arranque anterior, V3 fecha las semillas una sola vez, al arrancar la imagen nueva. Si después pasan más de 24 h, ejecutá `resetData`.

| Comando | Uso |
| --- | --- |
| `docker compose logs -f <servicio>` | Seguir los logs de un servicio, por ejemplo `api-gateway` o `web` |
| `docker compose up --build --wait` | Reconstruir después de editar el código y esperar los chequeos de salud |
| `docker compose --profile sims up --build --wait web query-service sim-a sim-b` | Reconstruir solo los servicios nombrados (y levantar sus dependencias) |
| `docker compose down` | Detener y retirar los contenedores y la red de Compose |

**[NOTE]**
Compose inicia las versiones compiladas. Dentro de la red de Compose, cada servicio se alcanza por su nombre (`postgres`, `keycloak`, `eureka-server`, `api-gateway`). Los puertos publicados están en `127.0.0.1`; el `.env` puede cambiarlos.

**Keycloak necesita un nombre de host único.** Los contenedores y el navegador deben usar la misma URL del issuer (`http://keycloak:8180/realms/interwallets`); si no, Auth.js rechaza el callback con `unexpected "iss"`. Por eso, una sola vez, agregá esta línea al archivo `hosts` de Windows (`C:\Windows\System32\drivers\etc\hosts`), desde PowerShell como administrador:

```powershell
Add-Content -Path C:\Windows\System32\drivers\etc\hosts -Value "127.0.0.1 keycloak"
```

Si corrés la web con `pnpm dev:web` y el backend con Compose, usá el mismo issuer en `apps/web/.env.local` (`AUTH_KEYCLOAK_ISSUER=http://keycloak:8180/realms/interwallets`, como en el ejemplo).

Keycloak importa el realm solo si todavía no existe en PostgreSQL. Si cambiás `realm-interwallets.json` o las URLs públicas, reiniciá la base de Keycloak (por ejemplo, `docker compose down -v`, que borra todas las bases locales) o ajustá el cliente desde la consola de administración.

**Despliegue en un VPS.** Las URLs públicas salen de variables de entorno; definilas en el `.env` del servidor:

| Variable | Valor local por defecto | Valor en el VPS |
| --- | --- | --- |
| `KEYCLOAK_PUBLIC_URL` | `http://keycloak:8180` | `https://auth.<dominio>` |
| `WEB_PUBLIC_URL` | `http://localhost:3000` | `https://<dominio>` |

Los contenedores resuelven el dominio público por DNS, así que en el VPS no hace falta tocar `hosts`. El proxy inverso debe enviar las cabeceras `X-Forwarded-*`; Keycloak (`KC_PROXY_HEADERS=xforwarded`) y Auth.js (`AUTH_TRUST_HOST=true`) las usan.

## 5. Verificar el arranque

**[SPEC]**
Accedé a estas direcciones con los puertos predeterminados. Si los cambiaste en `.env`, ajustá la URL.

| Servicio | Dirección | Resultado esperado |
| --- | --- | --- |
| `web` | [http://localhost:3000](http://localhost:3000) | Página de InterWallets |
| `query-service` | [http://localhost:8085/actuator/health](http://localhost:8085/actuator/health) | `{"status":"UP"}` |
| `eureka-server` | [http://localhost:8761](http://localhost:8761) | Consola de Eureka |
| `api-gateway` | [http://localhost:8080](http://localhost:8080) | Respuesta del gateway |

## 6. Historial de cambios

**[NOTE]**
- 1.10.0 · Claves independientes de Consentimientos y Transferencias.
- 1.9.0 · `/sim-admin` con `Content-Type: application/json` (sin él, 415); parámetros opcionales desde 2026-12-12. Cómo recuperar una base de simulador migrada desde otra rama (V3 en conflicto).
- 1.8.0 · Qué reconstruir después de editar un servicio y último cambio de cada servicio de Integración 3.
- 1.7.0 · Reinicio de los simuladores antes de una demo: semillas con fechas relativas (`resetData`, `staleData`).
- 1.6.0 · Lecturas reales de Integración 3: perfil `sims`, `CONSENT_MOCK_ENABLED` y `QUERY_MOCK_ENABLED` (por defecto `false`).
- 1.5.0 · Las URLs públicas de Keycloak y la web se configuran con `KEYCLOAK_PUBLIC_URL` y `WEB_PUBLIC_URL`; el realm toma las URIs de redirección de `INTERWALLETS_WEB_URL`. Notas para el VPS.
- 1.4.0 · Keycloak usa un único issuer, `http://keycloak:8180`, para navegador y contenedores; requiere la línea `127.0.0.1 keycloak` en el archivo hosts. Se elimina `AUTH_KEYCLOAK_PUBLIC_ISSUER`.
- 1.3.0 · El compose raíz incluye la infraestructura, los servicios del backend y la web; los simuladores van en el perfil `sims`.
- 1.2.0 · Eliminado `ms-queries`: se quitaron `QUERIES_PORT`, el arranque de Spring Boot y su verificación; la verificación usa `query-service`.
- 1.1.0 · Arranque del backend integrado con Nx y los atajos de pnpm.
- 1.0.0 · Requisitos y comandos para iniciar, verificar y detener el proyecto.
