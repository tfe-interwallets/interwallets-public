# InterWallets · Backend

Esqueleto del backend de InterWallets: esqueleto compilable, configuración, modelos de datos,
migraciones y seguridad base. **No contiene lógica de negocio**: los casos de uso están marcados
con `TODO`.

---

## 1. Stack y versiones

| Componente | Versión |
| --- | --- |
| JDK | 25 (`toolchain`) |
| Gradle | 9.9.3 (wrapper de la raíz) |
| Spring Boot | 4.2.0 |
| Spring Cloud | 2026.0.0 (release train compatible con Boot 4.2.x) |
| PostgreSQL | 17 |
| Keycloak | 26.8.2 |
| Kafka | 4.0.0 en modo KRaft |
| Redis | 7.4 |
| Flyway | gestionado por el BOM de Boot |
| Testcontainers | 2.0.5 |
| Observabilidad | `spring-boot-starter-opentelemetry` (Micrometer Tracing + OTel SDK/OTLP) |

Los BOMs se importan una sola vez en el `build.gradle.kts` de la raíz (equivalente Gradle al
`dependencyManagement` de un POM padre). Los nombres de starters se verificaron contra Maven
Central para Boot 4: `spring-boot-starter-webmvc`, `spring-boot-starter-flyway`,
`spring-cloud-starter-gateway-server-webflux`, `spring-cloud-starter-stream-kafka`, etc.

## 2. Estructura

```text
apps/backend/
├── docker-compose.yml            # PostgreSQL, Keycloak, Kafka, Redis, Eureka
├── Dockerfile                    # imagen de eureka-server
├── .env.example
├── docker/
│   ├── postgres/init/01-databases.sh
│   └── keycloak/realm-interwallets.json
├── common-model/                 # records/enums, sin Spring
├── eureka-server/
├── api-gateway/                  # WebFlux, rutas lb://, TokenRelay, Redis, circuit breaker
├── consent-service/
├── query-service/                # stateless, sin base de datos
├── transfer-service/
├── integration-service/
├── audit-service/
└── simulators/
    ├── sim-a/                    # contrato A
    ├── sim-b/                    # contrato B
    └── sim-c/                    # contrato C
```

Cada servicio respeta `api / application / domain / infrastructure`. `common-model` contiene
solo `Account`, `Balance`, `Movement`, `ProviderError` y enums asociados, sin dependencias de
Spring.

> **Decisión:** el backend vive en `apps/backend` dentro del monorepo. Sus módulos se registran
> en `settings.gradle.kts` de la raíz y se ejecutan con el Gradle Wrapper raíz, por lo que Nx los
> descubre como `:backend:<servicio>`. No tiene wrapper ni build raíz propios.

## 3. Puertos

| Servicio | Aplicación | Gestión / control |
| --- | --- | --- |
| api-gateway | 8080 | — |
| consent-service | 8082 | — |
| transfer-service | 8083 | — |
| integration-service | 8084 | — |
| query-service | 8085 | — |
| audit-service | 8086 | — |
| eureka-server | 8761 | — |
| sim-a | 9001 | 9101 |
| sim-b | 9002 | 9102 |
| sim-c | 9003 | 9103 |
| Keycloak | 8180 | — |
| PostgreSQL | 5432 | — |
| Kafka (host) | 29092 | — |
| Redis | 6379 | — |

## 4. Requisitos

- JDK 25 (`java -version`).
- Docker Desktop / Docker Engine con Compose v2.
- Para ejecutar los tests de integración: Docker en ejecución (Testcontainers).
- Los tests usan `@Testcontainers(disabledWithoutDocker = true)`: sin Docker se omiten en lugar
  de fallar.

## 5. Configuración

```bash
cd apps/backend
cp .env.example .env
```

Todos los valores de `.env.example` son **defaults locales de desarrollo**, no secretos reales.
`docker compose` lee `.env` automáticamente. Los `.yml` de los servicios ya traen los mismos
defaults, por lo que se pueden arrancar sin exportar variables.

Variables relevantes: `KEYCLOAK_ISSUER_URI`, `JWT_AUDIENCE`, `EUREKA_URL`, `KAFKA_BROKERS`,
`REDIS_HOST`, las URLs/credenciales de cada base y los puertos.

## 6. Levantar la infraestructura

```bash
cd apps/backend
docker compose up -d
docker compose ps
```

Incluye:

- PostgreSQL con una base y un rol de login por servicio (privilegios mínimos; sin superusuario,
  sin `CREATEDB`; solo `audit` recibe `CREATEROLE` porque su migración crea `audit_app`).
- Keycloak con el realm `interwallets` importado desde `docker/keycloak/realm-interwallets.json`.
  El JSON usa placeholders `${...}` resueltos por Keycloak desde variables de entorno. Define los
  client scopes estándar (`basic`, `roles`, `profile`, `email`, `acr`, `web-origins`) porque el
  import no los crea solo: sin `basic` falta el claim `sub` y sin `roles` falta
  `realm_access.roles`. Los usuarios de prueba incluyen email y nombre sintéticos porque el user
  profile declarativo de Keycloak 26 los exige para completar el login.
- Kafka KRaft, Redis y `eureka-server`.
- Eureka: <http://localhost:8761>.
- Keycloak Admin: <http://localhost:8180/admin> (`admin` / `admin_local` por defecto).

Las bases se crean en el primer arranque del volumen. Para recrearlas:
`docker compose down -v && docker compose up -d`.

## 7. Compilar y testear

Ejecutá los comandos desde la raíz del repositorio con el wrapper compartido.

```bash
./gradlew :backend:build     # Linux/macOS
.\gradlew.bat :backend:build # Windows PowerShell
```

También podés usar Nx, que incluye los módulos del backend en el grafo del monorepo.

```bash
pnpm exec nx run-many -t build -p ':backend:*'
pnpm exec nx build :backend:api-gateway
```

Equivale a `mvn -q verify`: compila todos los módulos, ejecuta tests y genera los `bootJar`.
Solo para compilar:

```bash
.\gradlew.bat :backend:compileJava :backend:compileTestJava
```

Tests incluidos:

- `contextLoads` por servicio (con PostgreSQL/Redis de Testcontainers donde aplica).
- Seguridad en cada servicio protegido: **401 sin JWT** y **200 en `/health-secured` con JWT
  válido** (clave RSA generada en el test, claims con `iss`, `aud`, `sub`, `scope` y
  `realm_access.roles`).
- Auditoría: `audit_app` puede insertar un evento, pero PostgreSQL rechaza `UPDATE` y `DELETE`
  sobre `audit_event` (prueba real de privilegios, no solo de intención).

Los tests de seguridad del gateway y los de `query-service` corren siempre (no necesitan
PostgreSQL); el `contextLoads` del gateway usa un contenedor de Redis cuando Docker está
disponible. Los servicios con PostgreSQL (`consent`, `transfer`, `integration`, `audit`) y los
simuladores usan Testcontainers y se omiten si Docker no está disponible; con Docker en ejecución
validan además las migraciones Flyway.

## 8. Ejecutar los servicios

Primero la infraestructura y Eureka. Luego, en terminales separadas y desde la raíz:

```bash
./gradlew :backend:api-gateway:bootRun
./gradlew :backend:consent-service:bootRun
./gradlew :backend:query-service:bootRun
./gradlew :backend:transfer-service:bootRun
./gradlew :backend:integration-service:bootRun
./gradlew :backend:audit-service:bootRun
./gradlew :backend:simulators:sim-a:bootRun
./gradlew :backend:simulators:sim-b:bootRun
./gradlew :backend:simulators:sim-c:bootRun
```

En PowerShell: `.\gradlew.bat :backend:consent-service:bootRun`. Con pnpm y Nx:
`pnpm dev:consent` o `pnpm exec nx bootRun :backend:consent-service`.

Orden sugerido: infraestructura → `eureka-server` (lo levanta Compose) → simuladores →
servicios de plataforma → `api-gateway`. Cada servicio aparece en Eureka con su nombre de
`spring.application.name`.

`eureka-server` también se puede ejecutar localmente con `./gradlew :backend:eureka-server:bootRun` en
lugar de Compose; en ese caso ajustar `EUREKA_URL` si se cambia el puerto.

## 9. Seguridad

### Modelo

- Keycloak es la única fuente de usuarios. El `user_id` es el claim `sub` (UUID). No hay tabla
  de usuarios, ni FK a usuarios, ni email/nombre en las bases de los servicios.
- Todos los servicios salvo Eureka y los simuladores son **resource servers JWT**.
- Validación: firma (JWKS del issuer), emisor, audiencia (`interwallets-api`) y vencimiento.
  El decoder usa `issuer-uri` y resuelve el issuer de forma perezosa (`SupplierJwtDecoder` en los
  servicios MVC y `SupplierReactiveJwtDecoder` en el gateway) para no bloquear el arranque si
  Keycloak aún no está disponible.
- Observabilidad: `spring-boot-starter-opentelemetry` provee el `Tracer` de Micrometer. Por
  defecto los spans se registran y correlacionan en logs, pero **no** se exportan
  (`management.tracing.export.enabled=false`) ni se envían métricas OTLP; activarlo con
  `TRACING_EXPORT_ENABLED=true` y un collector en `localhost:4318`.
- Method security habilitada (`@EnableMethodSecurity`; `@EnableReactiveMethodSecurity` en el
  gateway).
- Roles: `wallet-user`, `wallet-viewer`, `platform-admin` (se leen de `realm_access.roles`).
- Scopes: `accounts:read`, `transfers:write` (se leen del claim `scope`).
- El user id **siempre** sale del JWT (`@AuthenticationPrincipal Jwt`), nunca del body ni de la
  URL.

### Gateway

- Rutas `lb://` vía Eureka, `TokenRelay`, `RedisRateLimiter` (clave = `sub`) y filtro
  `CircuitBreaker` con fallback `/fallback`.
- Propaga `X-Correlation-Id` a partir del `traceId` de Micrometer (o preserva el entrante).
- `/internal/**` y `/sim-admin/**` están denegados explícitamente y no tienen rutas.
- El gateway **no recibe usuario ni contraseña**: el navegador hace authorization code + PKCE
  contra Keycloak y el BFF de Next.js llama al gateway con `Authorization: Bearer ...`.

### Realm importado

- Client confidencial `interwallets-web`.
- Authorization code habilitado, `directAccessGrantsEnabled: false`.
- PKCE `S256` obligatorio.
- `accessTokenLifespan: 300` (5 minutos).
- Brute force detection activo (`bruteForceProtected: true`, `failureFactor: 5`).
- Mapper de audiencia `interwallets-api`.
- Usuarios de prueba: `wallet.user` (wallet-user + wallet-viewer) y `platform.admin`
  (platform-admin). Ambos usan la contraseña `INTERWALLETS_TEST_USER_PASSWORD`.
- **TODO step-up:** el realm tiene el atributo `interwallets.step-up` como recordatorio; falta
  configurar un flujo de autenticación con ACR y `acr_values`.

### Probar 401 / 200 manualmente

Sin token:

```bash
curl -i http://localhost:8082/health-secured
# HTTP/1.1 401
```

Con token:

1. Generar un par PKCE:

```bash
VERIFIER=$(openssl rand -base64 48 | tr -d '\n=+/' | cut -c1-64)
CHALLENGE=$(printf '%s' "$VERIFIER" | openssl dgst -sha256 -binary | openssl base64 -A | tr '+/' '-_' | tr -d '=')
```

2. Abrir en el navegador (login con `wallet.user`):

```text
http://localhost:8180/realms/interwallets/protocol/openid-connect/auth?client_id=interwallets-web&response_type=code&scope=openid%20accounts:read%20transfers:write&redirect_uri=http://localhost:3000/api/auth/callback/keycloak&code_challenge=CHALLENGE&code_challenge_method=S256
```

3. Copiar `code` de la URL de redirección y canjearlo:

```bash
curl -s -X POST http://localhost:8180/realms/interwallets/protocol/openid-connect/token \
  -d grant_type=authorization_code \
  -d client_id=interwallets-web \
  -d client_secret="$INTERWALLETS_WEB_CLIENT_SECRET" \
  -d redirect_uri=http://localhost:3000/api/auth/callback/keycloak \
  -d code="$CODE" \
  -d code_verifier="$VERIFIER"
```

Luego:

```bash
curl -i -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8082/health-secured
# HTTP/1.1 200, body con status/service/userId
```

El endpoint existe en gateway, consent, query, transfer, integration y audit. Los tests de
seguridad automatizados hacen esta misma verificación con un JWT firmado localmente.

### Endpoints mock (Integración 1)

> ⚠️ **MOCK — datos EN MEMORIA, NO PERSISTENTES, solo camino feliz.** El estado vive en un `Map` por
> usuario (`sub` del JWT) y se pierde al reiniciar el servicio. No usa la base de datos ni los
> proveedores. Todo el código está en `infrastructure/mock/` de cada servicio y se marca con
> `[ESCENARIO-DESACTIVADO]` lo que el mock del front simulaba y acá no existe. Detalle en
> `docs/implementation/integration-1-Full-Back-mocks.md`.

| Servicio | Método y ruta | Autorización | Respuesta |
| --- | --- | --- | --- |
| query | `GET /api/queries/balances` | `SCOPE_accounts:read` | Saldo por billetera (`BalanceSnapshot`). |
| query | `GET /api/queries/movements?from=&to=` | `SCOPE_accounts:read` | Historial unificado (`MovementHistory`); `from`/`to` son instantes ISO-8601 opcionales e inclusivos. |
| transfer | `GET /api/transfers` | `SCOPE_accounts:read` | Saldos por cuenta e historial (`TransferSnapshot`). |
| transfer | `POST /api/transfers` + header `Idempotency-Key` | `SCOPE_transfers:write` | `TransferResult`; 400 si el borrador o la clave son inválidos. |
| transfer | `POST /api/transfers/{id}/check` | `SCOPE_transfers:write` | `TransferResult`; una pendiente pasa a completada; 404 si no existe. |
| consent | `GET /api/consents/wallets` | `SCOPE_accounts:read` | Vínculos, hora de sincronización y saldos (`WalletSnapshot`). |
| consent | `POST /api/consents/wallets/{provider}/{link\|revoke\|reactivate}` | rol `wallet-user` | `WalletSnapshot`; 409 si la transición no está permitida. |

El mock de consent queda detrás de `CONSENT_MOCK_ENABLED` (`app.consent.mock-enabled`, por defecto `true`).
Con `false` no se registra y solo responde la API persistente de la sección siguiente.

### consent-service persistente

Vinculaciones y consentimientos en PostgreSQL (migración `V2__consent_core.sql`). Cubre RF-03 a RF-07,
RF-48, RF-49 y T-18. El usuario siempre es el `sub` del token; un recurso de otro usuario responde 404.

| Método y ruta | Autorización | Respuesta |
| --- | --- | --- |
| `GET /api/consent/providers` | `SCOPE_accounts:read` | `ProvidersResponse`: sim-a, sim-b y sim-c con estado `not_linked`, `linked`, `expired` o `revoked`, alcance, vencimiento y cuentas enmascaradas. |
| `POST /api/consent/providers/{id}/link`, body opcional `{"scope":"READ"\|"TRANSFER"}` | rol `wallet-user`; `TRANSFER` exige además `SCOPE_transfers:write` | `ProviderView`. Idempotente; pasar de READ a TRANSFER emite un consentimiento nuevo. |
| `DELETE /api/consent/providers/{id}` | rol `wallet-user` | `ProviderView` revocado. Idempotente. |
| `POST /api/consent/providers/{id}/renew` | rol `wallet-user` | `ProviderView`; nuevo consentimiento con el mismo alcance, sin desvincular. 409 si está revocado. |
| `GET /internal/consent/accounts?scope=READ\|TRANSFER` | `SCOPE_accounts:read` | `List<Account>` con consentimiento vigente. Para query y transfer; el gateway deniega `/internal/**`. |

Errores en formato `ProblemDetail`: proveedor desconocido o vínculo inexistente → 404, transición no
permitida o cambio concurrente → 409, alcance inválido → 400.

| Variable | Default | Efecto |
| --- | --- | --- |
| `CONSENT_TTL` | `P90D` | Vigencia de cada consentimiento (ISO-8601). Valor provisional. |
| `CONSENT_MOCK_ENABLED` | `true` | Activa el mock `/api/consents/wallets`. Pasar a `false` cuando el front migre. |

Decisiones:

- El vencimiento se aplica al consultar: un vínculo `linked` con el consentimiento vencido pasa a `expired`
  al listarlo, y `/internal/consent/accounts` lo excluye siempre.
- Un vínculo revocado es historial. Volver a vincular crea una fila nueva; el índice único parcial
  `(user_sub, provider_code) WHERE status <> 'REVOKED'` impide dos vínculos vigentes, también ante
  pedidos concurrentes.
- Las cuentas salen de un catálogo local con los datos sintéticos de cada simulador
  (`ProviderCatalog`), detrás de `ProviderAccountsPort`. Todos los usuarios ven las mismas cuentas
  hasta que integration-service exponga sus endpoints.

- La vinculación, renovación, revocación y detección de vencimiento guardan un evento en la misma transacción. El mensaje `interwallets.audit.consent` se emite tras la confirmación.

Pendientes de consent-service: ver `docs/implementation/consent-ms-build1/consent-service-v1-review.md` §7.

**[BUG] corregido en Integración 1:** el `SecurityConfig` de cada servicio leía el claim `scope` con
`getClaimAsStringList`, que deja el string de Keycloak (`"openid profile accounts:read …"`) como un único
elemento. Ninguna autoridad `SCOPE_…` coincidía con tokens reales. Ahora el claim se separa por espacios.

**[NOTE]** La seguridad de los seis servicios (api-gateway incluido) vive en `common-security`, una auto-configuración
de Spring Boot: `SecurityFilterChain` stateless, `JwtDecoder` perezoso con validación de issuer y audiencia
(`JwtValidation`), y conversión de scopes y roles de Keycloak (`KeycloakAuthorities`). Cada servicio solo declara
`app.security.audience`; el gateway agrega `app.security.public-paths` y `app.security.denied-paths`. Un servicio
puede reemplazar cualquier bean declarando el suyo (`@ConditionalOnMissingBean`).

## 10. Persistencia y migraciones

Flyway corre al arrancar cada servicio con `spring.jpa.hibernate.ddl-auto=validate`.

| Servicio | Tablas |
| --- | --- |
| consent | `provider_link`, `consent`, `linked_account`, `provider_credential`, `consent_audit_event`, `consent_audit_delivery` |
| transfer | `transfer_order`, `transfer_leg`, `idempotency_record`, `outbox_event` |
| integration | `provider`, `provider_capability` (+ semilla sim-a/b/c) |
| audit | `audit_event` |
| query | sin tablas |

Detalles: UUID como PK, `Instant`/`timestamptz`, `numeric(19,4)` para importes,
`amount > 0`, `@Version` en `transfer_order`, `payload jsonb` en `outbox_event`,
`unique (link_id, external_account_id)`, PK compuesta `(user_id, idem_key)` y
`unique (order_id)` en idempotencia.

### Rol append-only de auditoría

`audit-service` usa dos credenciales:

- `spring.flyway.user = audit` (dueño de la base) para migrar.
- datasource = `audit_app`, rol creado por `V1__init.sql` con `SELECT` e `INSERT` únicamente.

La migración revoca `UPDATE`, `DELETE` y `TRUNCATE` sobre `audit_event` para `audit_app`; la
restricción la impone PostgreSQL, no solo la aplicación. El password del rol llega por el
placeholder Flyway `audit_app_password` (`AUDIT_APP_DB_PASSWORD`), nunca desde el repositorio.

## 11. Eventos y auditoría

| Tópico | Productor / consumidor | Binding |
| --- | --- | --- |
| `transfer.events` | transfer-service (outbox) | `transferEvents-out-0` |
| `audit.events` | consent-service → audit-service | `auditEvents-out-0` → `auditEvents-in-0` |
| `user.events` | consent-service (`UserDeleted`) | `userDeleted-in-0` |

`userDeleted` sigue siendo un stub: para activarlo, definir `KAFKA_FUNCTIONS=userDeleted` en
consent-service. En audit-service, `auditEvents` guarda los eventos con `resource_ref` enmascarado
(C2). Su bean se crea con `APP_AUDIT_EVENTS_ENABLED=true`, como `transferEvents` con
`APP_TRANSFER_INTEGRATED=true`, y se conecta agregándolo a `KAFKA_FUNCTIONS`
(`transferEvents;auditEvents`). Por defecto `KAFKA_FUNCTIONS` queda vacío y el bean no se
registra, así que el servicio arranca sin intentar conectarse a Kafka.

El perfil integrado activa `APP_CONSENT_AUDIT_PUBLISH`. Cada evento pendiente se envía a Kafka con su propio identificador. Tras el acuse se guarda un recibo en `consent_audit_delivery`. El consumidor conserva una sola fila por identificador aunque se repita el envío. Sin Kafka queda el historial local en PostgreSQL.

Los accesos se consultan en Keycloak y los rechazos HTTP en el registro `interwallets.audit.access` del gateway. Consultá el [contrato y la guía de verificación](../../docs/implementation/consent-access-audit.md).

## 12. Simuladores

Cada uno tiene base propia, datos sintéticos con semilla y un contrato distinto:

| | sim-a | sim-b | sim-c |
| --- | --- | --- | --- |
| IDs | `A-0001` | `B10001` | `10001` |
| Paginación | offset/limit | cursor | offset |
| Importes | decimal string | minor units (`long`) | minor units (string) |
| Fechas | ISO-8601 Instant | epoch millis | `dd/MM/yyyy` |
| Saldo | disponible | contable (LEDGER) | disponible (centavos) |
| Rutas | `/accounts` | `/v1/wallets` | `/api/cuentas` |

Control en el puerto de gestión, bajo `/sim-admin`. Es un endpoint de Actuator: los `POST` llevan `Content-Type: application/json` (sin él, 415) y cada parámetro es opcional; también pueden ir en un cuerpo JSON (`-d '{"resetData":true}'`).

```bash
# estado actual
curl http://localhost:9101/sim-admin

# latencia de 500 ms y 30 % de fallos
curl -X POST "http://localhost:9101/sim-admin?latencyMs=500&failureRate=0.3" -H "Content-Type: application/json"

# caída total / datos desactualizados
curl -X POST "http://localhost:9101/sim-admin?down=true" -H "Content-Type: application/json"
curl -X POST "http://localhost:9101/sim-admin?staleData=true" -H "Content-Type: application/json"

# reiniciar estado y datos sintéticos
curl -X POST "http://localhost:9101/sim-admin?resetData=true" -H "Content-Type: application/json"
```

Salud del simulador (management port): `http://localhost:9101/health`.

Los simuladores **no** se registran en Eureka: representan proveedores externos y se invocan
por URL configurada (`SIM_A_URL`, etc.).

## 13. Resiliencia (integration-service)

Instancias por proveedor (`sim-a`, `sim-b`, `sim-c`) para TimeLimiter, Retry, CircuitBreaker y
Bulkhead. Perfiles de Spring:

| Perfil | Efecto |
| --- | --- |
| `baseline` (default) | solo timeout; retry deshabilitado (`max-attempts: 1`), CB prácticamente cerrado |
| `retry` | 3 intentos con backoff exponencial |
| `cb` | circuit breaker activo |
| `full` | retry + circuit breaker |

Ejemplo: `SPRING_PROFILES_ACTIVE=full ./gradlew :backend:integration-service:bootRun`.

Los valores son provisionales (`TODO`: ajustar tras la corrida piloto). El retry debe aplicarse
**solo a lecturas**; el cableado de anotaciones/fallbacks por método queda pendiente.

## 14. TODOs y decisiones asumidas

### TODOs

- Configurar step-up/ACR en Keycloak (browser flow + `acr_values`).
- Implementar adaptadores HTTP reales de sim-a/b/c y su mapeo a `common-model`.
- Cablear Resilience4j a los métodos de lectura (retry solo lecturas) y ajustar valores con una
  corrida piloto.
- Implementar `OutboxPublisher` (claim, publicación a `transfer.events`, `published_at`,
  reintentos) y el `Supplier` que active el binding.
- Implementar transferencias, idempotencia y compensación. (Consentimiento y vinculación: hechos en
  consent-service; quedan sus pendientes de la sección 9.)
- Reemplazar el catálogo local de cuentas de consent-service por un cliente de integration-service.
- Implementar el consumidor `UserDeleted` (revocar vínculos y borrar credenciales).
- Evaluar la cadena de hashes como refuerzo de la auditoría.
- Completar los clientes de query-service (RestClient load-balanced, propagación de Bearer y
  correlation id).
- Contratos de API (OpenAPI) y tests de contrato entre servicios/simuladores.
- CORS del gateway para el BFF y política de cookies/sesión del frontend.
- Containerizar el resto de los servicios en Compose (hoy solo Eureka se construye en Docker).
- Rotación del password de `audit_app` (el placeholder solo aplica en la primera migración).
- Tests de constraints de las demás migraciones (hoy solo se valida el esquema con Hibernate y,
  para auditoría, el rechazo real de `UPDATE`/`DELETE`).

### Decisiones

- `apps/backend/` es un conjunto de módulos del build Gradle raíz; usa el wrapper compartido y Nx
  los descubre como `:backend:<servicio>`.
- Paquete base `com.interwallets.<servicio>`; los guiones desaparecen
  (`api-gateway` → `com.interwallets.gateway`).
- `transfer_order.source_account_id` / `dest_account_id` son UUID que referencian
  `linked_account.id` del consent-service, sin FK cruzada.
- `consent.scopes` es una columna con un único valor `READ|TRANSFER` (el enunciado la nombra en
  plural); si se necesitan múltiples scopes por consentimiento, migrar a tabla puente.
- `query-service`, `eureka-server` y el gateway no usan Testcontainers en `contextLoads` porque
  no tienen base de datos; gateway usa Redis cuando hay Docker. El resto usa PostgreSQL/Redis.
- Los simuladores no se registran en Eureka (son proveedores externos).
- El gateway valida el JWT como resource server y además aplica `TokenRelay`; el header
  `Authorization` también se reenvía por el comportamiento estándar de Gateway.
- El rol `audit` recibe `CREATEROLE` en el init de desarrollo porque la migración crea
  `audit_app`. En producción, el rol de migración debe separarse y rotarse.
- `.env.example` contiene solo credenciales locales de desarrollo; cualquier entorno real debe
  usar un gestor de secretos.
- Los usuarios de prueba viven solo en Keycloak e incluyen email y nombre sintéticos porque el
  user profile de Keycloak 26 los exige; el backend sigue sin tabla de usuarios ni columnas de
  email/nombre, y usa únicamente el claim `sub` como `user_id`.
- El realm declara los client scopes estándar que Keycloak no crea durante un import parcial;
  `basic` aporta `sub` y `roles` aporta `realm_access.roles`. El cliente BFF usa authorization
  code + PKCE (S256) con secreto de cliente, sin credenciales en el gateway.
- Los tests de Testcontainers se omiten si no hay Docker; para la verificación completa se
  requiere Docker en ejecución.
