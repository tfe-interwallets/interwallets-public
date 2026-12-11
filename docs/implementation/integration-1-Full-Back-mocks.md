# Integración 1 — Front consumiendo el backend con datos mockeados
**Version 1.2.0** · InterWallets · 2026-12-10

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## Contexto

**[NOTE]**

Hoy `apps/web` obtiene todos sus datos de MSW en el navegador (`/api/demo/*`) y nunca llama al backend. El objetivo es dejar la cadena real armada de punta a punta para que el deploy sea más simple más adelante:

**UI → BFF Next (`/api/bff/*`) → api-gateway → servicio → respuesta mockeada en memoria.**

Los servicios devuelven los mismos datos y las mismas formas que hoy devuelven los mocks del front, así la UI no cambia. El análisis previo está en `docs/implementation/integration-0-analisis-Next-Mocks.md`.

### Decisiones tomadas con el usuario

**[SPEC]**
- **Contrato:** el backend devuelve exactamente las formas que hoy consume el front (`BalanceSnapshot`, `MovementHistory`, `TransferSnapshot`/`TransferResult`, `WalletSnapshot`). No se adapta nada en el BFF.
- **Solo camino feliz:** los parámetros de escenario `scenario`, `retry`, `refresh`, `query`, `fail`, `demo`, `result`, `verification`, `outcome` y `accounts=all` **se desactivan, no se borran**. Quedan comentados y documentados en el código, porque la próxima iteración va a probar cada escenario (ver §0.2).
- **Estado en memoria por usuario** (`Map` indexado por el `sub` del JWT). **No es persistente:** se pierde al reiniciar el servicio. Queda señalizado de forma muy visible (ver §0.1).
- **El front no borra el código demo:** el worker MSW, los handlers, los endpoints `/api/demo/*`, los escenarios y los fixtures quedan como **código muerto, comentado o desconectado, nunca eliminado** (ver §0.3).
- **El catálogo Sauce/Junco/Ceibo y los tipos literales se quedan en el front.** Desacoplarlos queda para otro ticket. El backend usa los mismos ids (`sauce-main`, `junco-main`, `junco-savings`, `ceibo-main`; proveedores `sauce`, `junco`, `ceibo`).
- **La fecha "hoy" pasa a ser la real.** El backend siembra los datos con fechas relativas al día de la consulta, con los mismos desfasajes que los fixtures actuales (2026-12-01 pasa a ser hoy, 2026-11-30 pasa a ser ayer, etc.).
- **Fuera de alcance:** notificaciones, nombre de perfil, pie "Datos simulados" y renombrar los archivos `demo-*.ts`.

---

## 0. Convenciones de señalización (aplican a todo el ticket)

### 0.1 Mock del backend

**[SPEC]**
- Todo el código mock vive en un paquete propio `com.interwallets.<svc>.infrastructure.mock`.
- Cada clase lleva un Javadoc de cabecera estándar:
  ```java
  /**
   * ⚠️ MOCK — INTEGRACIÓN 1. Datos de ejemplo EN MEMORIA, NO PERSISTENTES.
   * El estado vive en un Map por usuario (sub del JWT) y se pierde al reiniciar el servicio.
   * No usa base de datos ni proveedores reales. Reemplazar por la implementación real.
   * SOLO CAMINO FELIZ: no simula respuestas parciales, caídas de proveedor ni fallas forzadas.
   */
  ```
- Al arrancar se registra un `log.warn("MOCK activo: <svc> responde datos en memoria no persistentes")`.
- Los controllers que usan el mock lo indican en su Javadoc.

### 0.2 Escenarios desactivados (para la próxima iteración de pruebas)

**[SPEC]**
- **Marcador único para buscar con grep: `[ESCENARIO-DESACTIVADO]`.**
- En cada lugar donde se leía o enviaba un parámetro de escenario, el código original queda **comentado**, junto con un bloque que explica:
  - qué parámetro era y qué valores aceptaba;
  - qué simulaba;
  - qué UI dispara.

  Ejemplo:
  ```ts
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
  // ?scenario=partial|error|empty → simulaba: Junco sin respuesta | todas caídas | historial vacío.
  // UI afectada: MovementsNotice (parcial/interrumpido) y estado vacío.
  // Reactivar en la iteración de pruebas de escenarios.
  // const scenario = params.scenario === "partial" || ... ;
  ```
- Inventario de lugares, para que sea completo:

  | Parámetro | Pantalla | Dónde queda comentado |
  |---|---|---|
  | `query=initial\|refresh` | Saldos | `get-balances.ts`, `balances-view.tsx` |
  | `scenario`, `retry` | Movimientos | `movements/page.tsx`, `movements-view.tsx`, `get-movements.ts` |
  | `scenario`, `result`, `verification`, `outcome` en el body | Transferencias | `transfers/page.tsx`, `transfers-view.tsx`, `request-transfers.ts` |
  | `scenario`, `fail`, `demo`, `accounts=all`, `refresh` | Billeteras | `wallets/page.tsx`, `wallets-view.tsx`, `request-wallets.ts` |

- En el backend, el Javadoc de cada controller lista los escenarios que el mock **no** implementa, con el mismo marcador.

### 0.3 Código demo del front: muerto, no borrado

**[SPEC]**
- **Marcador para buscar con grep: `[MOCK-DEMO-INACTIVO]`.**
- **Llamadas a `startDemoWorker()` y `fetch` a `/api/demo/*`** en los 4 clientes: se comentan con el marcador. La llamada real a `/api/bff/*` queda inmediatamente debajo.
- **`mocks/` (browser, handlers, unavailable), `public/mockServiceWorker.js`, la dependencia `msw`, el bloque `"msw"` y el alias `#demo-worker` en `package.json`:**
  - Se conservan intactos, para que reactivarlos sea trivial y el typecheck siga pasando.
  - Nada los importa.
  - Cada archivo de `mocks/` lleva un comentario de cabecera con el marcador: "inactivo desde Integración 1, ninguna pantalla lo usa".
- **Constantes demo en `lib/*/demo-*.ts`** (`demo*Endpoint`, tipos `*Scenario`, `exampleBalances`, `exampleMovements`, `exampleTransferHistory`, `walletBalances`, `walletAccountBalance`, `demoSyncTime`, `demoMovementsDay`, `nextTransferRecord`):
  - Se conservan, porque los handlers MSW y la guía rápida las siguen importando.
  - Se comentan los **usos** en las pantallas, con el marcador.
- **`signIn_mock`, `demoSessionEndpoint` y `demoSessionCookie`:** se conservan con el marcador, porque ya eran código muerto.

---

## 1. Backend

**[NOTE]**

Patrones a reutilizar:
- `@PreAuthorize` con `SCOPE_accounts:read` / `SCOPE_transfers:write` y `@AuthenticationPrincipal Jwt`, como en `apps/backend/query-service/.../api/QueryController.java`.
- DTOs como `record` en `api/`.
- Tests con `@SpringBootTest(RANDOM_PORT)` + `JwtTestConfig`, como en `QuerySecurityTests` y en los `*ApplicationTests`.

### 1.1 query-service (sin estado)

**[SPEC]**
Archivos: `QueryController.java` y uno nuevo `infrastructure/mock/MockQueryFixtures.java`.

- `GET /api/queries/balances` (`SCOPE_accounts:read`) devuelve `{time:"HH:mm", wallets:{Sauce:{cents,time}, Junco:{…}, Ceibo:{…}}}`.
  - Los valores salen de `exampleBalances` (5.840.000 / 3.440.000 / 3.260.000).
  - La hora es la actual en `America/Argentina/Buenos_Aires`.
- `GET /api/queries/movements` (`SCOPE_accounts:read`) devuelve `{consultedAt, movements:[los 5 de exampleMovements], scopedMovements:[el de junco-savings], unavailableWallets:[]}`. Las fechas son relativas a hoy y los ids se generan como `IW-yyMMdd-NNNN`.
- **Se mantienen y se completan con datos hardcodeados** los endpoints por cuenta:
  - `GET /api/queries/accounts/{accountId}/balance` devuelve `{accountId, cents, time}`. Usa los mismos saldos por cuenta que `walletBalances`. Si la cuenta no existe, responde 404.
  - `GET /api/queries/accounts/{accountId}/movements` devuelve `Movement[]` filtrados por cuenta, a partir de los mismos fixtures.
  - La UI todavía no los consume (usa los agregados). Quedan disponibles por el BFF para la próxima iteración.
- `GET /api/queries/accounts` se mantiene sin cambios: sigue usando el stub `ConsentServiceClient`, que devuelve una lista vacía.
- **Limitación aceptada:** estos saldos y movimientos no reflejan las transferencias nuevas, porque ese estado vive en transfer-service. Se documenta en el Javadoc.

### 1.2 transfer-service (estado en memoria)

**[SPEC]**
Archivos nuevos: `api/TransferController.java`, DTOs en `api/`, `infrastructure/mock/MockTransferStore.java`.

- Estado por `sub`: `{balances, history, tokens}`.
  - Se siembra con `walletBalances` (sauce-main 5.840.000, junco-main 2.440.000, junco-savings 1.000.000, ceibo-main 3.260.000).
  - Se siembra con los 5 registros de `exampleTransferHistory`, con fechas relativas a hoy.
- `GET /api/transfers` (`SCOPE_accounts:read`) devuelve `TransferSnapshot {balances, history}`.
- `POST /api/transfers` (`SCOPE_transfers:write`) con header `Idempotency-Key` (UUID) y body `{account, destination, cents}`. Devuelve `TransferResult {snapshot, transfer}`.
  - **Validación:** las mismas reglas que el handler MSW. Si falla, responde 400.
  - **Idempotencia:** si se repite el token, devuelve la misma transferencia.
  - **Resultado:** si `cents > saldo`, queda `rejected` con `rejection:"balance"`. Esto no es un escenario forzado: es la regla de negocio. Si no, queda `completed`: se debita el origen y se acredita el destino.
  - El resultado ya no lo elige el cliente (`outcome`), queda `[ESCENARIO-DESACTIVADO]`.
- `POST /api/transfers/{id}/check` (`SCOPE_transfers:write`) devuelve `TransferResult`.
  - Si la transferencia está `pending`, pasa a `completed` y acredita el destino. Así el registro pendiente sembrado sigue permitiendo probar "Consultar estado".
  - Si el id no existe, responde 404.
- Las entidades JPA y Flyway existentes no se tocan.

### 1.3 consent-service (estado en memoria)

**[SPEC]**
Archivos nuevos: `api/WalletController.java`, DTOs, `infrastructure/mock/MockWalletStore.java`. La ruta del gateway `/api/consents/**` ya existe.

- Estado por `sub`: inicialmente los 3 proveedores en estado `linked`, con **todas** sus cuentas. Junco tiene 2 cuentas.
- `GET /api/consents/wallets` (`SCOPE_accounts:read`) devuelve `WalletSnapshot {connections, unavailable:[], syncedAt:"HH:mm", balances:{accountId:cents}}`.
  - **Contrato extendido mínimo:** `syncedAt` reemplaza a `demoSyncTime`, y `balances` reemplaza a `walletBalances`/`walletAccountBalance`.
- `POST /api/consents/wallets/{provider}/{operation}`, con `operation` ∈ `link|revoke|reactivate`, devuelve `WalletSnapshot`.
  - Usa las mismas reglas de transición que el handler MSW. Una transición inválida o un proveedor desconocido responde 409.
  - Keycloak no tiene un scope de consents, así que la autorización es `hasRole('wallet-user')`.

### 1.4 Tests backend

**[SPEC]**
Un test por endpoint nuevo, con el patrón existente de `JwtTestConfig`:
- 401 sin token.
- 200 y forma de la respuesta.
- **Saldo y movimientos por cuenta:** caso existente y 404.
- **Transferencias:** débito y crédito, idempotencia, rechazo por saldo, check de un pendiente y 404.
- **Billeteras:** link, revoke, reactivate y 409.
- **Aislamiento:** dos usuarios distintos no comparten estado.

---

## 2. BFF Next — `apps/web/app/api/bff/[...path]/route.ts`

**[SPEC]**

- **Reestructurar la tabla de rutas:**
  - Cada entrada tiene `method`, un `pattern` por segmentos con parámetros (por ejemplo `["wallets", ":provider", ":operation"]`), un `validate` opcional y `gatewayPath(params)`.
  - `routeFor` evalúa **cada** ruta contra su propio patrón. Esto corrige el bug actual (comentario `[BUG corregido]` que explica qué pasaba antes).
  - Mover la tabla y el matcher a `apps/web/lib/server/bff-routes.ts` y agregar `bff-routes.test.ts` (vitest, mismo patrón que `lib/access/session-policy.test.ts`).
- **Rutas (se conservan todas las existentes):**

  | BFF | Gateway |
  |---|---|
  | `GET accounts` | `/api/queries/accounts` |
  | `GET accounts/:id/balance` | `/api/queries/accounts/{id}/balance` |
  | `GET accounts/:id/movements` | `/api/queries/accounts/{id}/movements` |
  | `GET balances` | `/api/queries/balances` |
  | `GET movements` | `/api/queries/movements` |
  | `GET transfers` / `POST transfers` | `/api/transfers` |
  | `POST transfers/:id/check` | `/api/transfers/{id}/check` |
  | `GET wallets` | `/api/consents/wallets` |
  | `POST wallets/:provider/:operation` | `/api/consents/wallets/{provider}/{operation}` |

- **Reenviar el header `Idempotency-Key`** en los POST.
- **Errores, documentados con un bloque de comentario en `errorResponse` y en el mapeo de status:**
  - Antes, cualquier status 4xx distinto de 401/403 se convertía en 500.
  - Ahora 400, 404 y 409 pasan con su código y un `error` (`bad_request`, `not_found`, `conflict`).
  - 401 y 403 se mantienen.
  - 5xx del gateway → 502.
  - Timeout del BFF (10 s) → 504.
  - Comentario aparte: el gateway tiene un circuit breaker de 5 s que responde 503 → el BFF lo devuelve como 502.
- **Campo `scope`:** se elimina de la tabla, con un comentario que lo explica: nunca se verificaba en el BFF; la autorización real la aplica cada servicio con `@PreAuthorize` sobre los scopes del JWT (`accounts:read`, `transfers:write`, rol `wallet-user`). El comentario lista qué scope exige cada ruta, como referencia.

---

## 3. Front

### 3.1 Clientes (`lib/*/get-*.ts`, `lib/*/request-*.ts`)

**[SPEC]**
- Nuevo helper `apps/web/lib/bff.ts`: `bffFetch<T>(path, {method, body, headers, signal})` con `cache:"no-store"` y `redirect:"error"`. Lanza un error si la respuesta no es `ok`.
- Funciones:
  - `getBalances(signal)` → `GET /api/bff/balances`.
  - `getMovements(signal)` → `GET /api/bff/movements`.
  - Transferencias:
    - `getTransfers(signal)`.
    - `sendTransfer(draft, token, signal)`: POST con el header `Idempotency-Key`.
    - `checkTransfer(id, signal)`.
  - Billeteras:
    - `getWallets(signal)`.
    - `changeWallet(provider, operation, signal)`.
- En cada cliente, el bloque viejo queda comentado con `[MOCK-DEMO-INACTIVO]`: `startDemoWorker`, la URL `/api/demo/*` y los parámetros de escenario.

### 3.2 Páginas y vistas

**[SPEC]**
Los escenarios quedan comentados, no borrados. Se mantiene la prop `example`, que usa la guía rápida.

- **`movements/page.tsx` y `movements-view.tsx`:** se comentan el parseo de `scenario` y el flag de retry (`attempt > 0`) con `[ESCENARIO-DESACTIVADO]`. "Reintentar" sigue funcionando: vuelve a consultar.
- **`transfers/page.tsx` y `transfers-view.tsx`:**
  - Se comentan `scenario`, `result`/`outcome` y `verification`.
  - Se mantiene `?tab=history`.
  - El token `crypto.randomUUID()` pasa al header.
- **`wallets/page.tsx` y `wallets-view.tsx`:** se comentan `scenario`, `fail`, `demo` (y su `legacyFailures`), `accounts=all` y la lógica `failure`/`failedOnce`.
- **`wallet-card.tsx`:** los saldos salen de `snapshot.balances` y la hora de `snapshot.syncedAt`. Los usos de `walletAccountBalance` y `demoSyncTime` quedan comentados con `[MOCK-DEMO-INACTIVO]`.
- **`balances-view.tsx`:** se comenta el parámetro `query`. La lógica de `ceiboRecovered` no se toca.

### 3.3 Fecha real

**[SPEC]**
- Agregar un helper `today()` en `lib/movements/movement-filters.ts`. Se usa en `getMovementDateRange` y en `movements-date-picker.tsx`.
- Los usos de `demoMovementsDay` quedan comentados con `[MOCK-DEMO-INACTIVO]`. La constante se conserva, porque la usan los handlers MSW.
- `nextTransferRecord` se conserva (lo usa el handler MSW). El front ya no lo llama porque la referencia la genera el backend.

### 3.4 Guía rápida

**[SPEC]**
- Sigue usando los fixtures `example*` estáticos, que quedan en sus archivos actuales.
- Se ajusta a las props nuevas. Las props de escenario que pasaba (`scenario`, `outcome`, `verification`) quedan comentadas con `[ESCENARIO-DESACTIVADO]`.
- El `WalletSnapshot` de ejemplo agrega `balances` y `syncedAt` a partir de `walletBalances` y `demoSyncTime`.

---

## 4. Documentación

**[SPEC]**
- `docs/implementation/integration-1-Full-Back-mocks.md`: este plan (Paso 0), con el contrato final de endpoints.
- `docs/implementation/integration-0-analisis-Next-Mocks.md`:
  - Quitar el `[?]` sobre `plan-integracion-2`, que corresponde a otra rama.
  - Enlazar al doc de Integración 1.
  - Subir la versión a 1.1.0.
- `docs/temporal/screen-tests.md`: marcar como **desactivadas** (no borrar) las pruebas por `?scenario=`, `?fail=`, `?result=`, `?verification=` y `accounts=all`, con referencia a `[ESCENARIO-DESACTIVADO]`.
- `apps/backend/README.md`: agregar la lista de endpoints mock nuevos, marcada como no persistente.

---

## 5. Verificación

**[SPEC]**
1. **Backend:** `.\gradlew.bat :backend:query-service:test :backend:transfer-service:test :backend:consent-service:test`. Consent y transfer necesitan Docker para Testcontainers.
2. **Front:** `pnpm typecheck`, `pnpm lint` y `pnpm test:web`, que incluye el test nuevo de `bff-routes`.
3. **Búsquedas de control:**
   - `startDemoWorker(` sin comentar en `apps/web/lib` y `app` no debe dar resultados.
   - `[ESCENARIO-DESACTIVADO]` y `[MOCK-DEMO-INACTIVO]` deben aparecer en todos los lugares del inventario §0.2/§0.3.
4. **Integración:** `docker compose up --build --wait` y login con `wallet.user`. Luego recorrer cada pantalla:
   - **Saldos:** total completo.
   - **Movimientos:** filtros de 7 y 30 días con datos.
   - **Transferencias:** enviar una completa, una rechazada por saldo y consultar el estado del pendiente.
   - **Billeteras:** revocar, reactivar y vincular.
   - **Red:** en DevTools, todas las llamadas van a `/api/bff/*` y ninguna a `/api/demo/*`, y no se registra un service worker.
5. **Rutas por cuenta:** desde el navegador logueado, `GET /api/bff/accounts/sauce-main/balance` y `GET /api/bff/accounts/sauce-main/movements` responden 200, y con una cuenta inexistente responden 404.
6. **No persistencia:** reiniciar `transfer-service` y `consent-service`, y confirmar que el estado vuelve a la semilla.

---

## 5bis. Hallazgos durante la implementación

**[BUG]**
El `SecurityConfig` de cada servicio (gateway, consent, query, transfer, integration, audit) leía el claim `scope` con `getClaimAsStringList("scope")`. Keycloak manda `scope` como **un solo string separado por espacios** (`"openid profile accounts:read transfers:write"`), así que quedaba una única autoridad `SCOPE_openid profile …` y ningún `hasAuthority('SCOPE_accounts:read')` coincidía con tokens reales (403). Se corrigió separando el claim por espacios (también acepta una lista). El test de query-service usa ahora un `scope` con varios valores como regresión.

**[BUG]**
`lib/server/auth-token.ts` leía el access token de una propiedad no enumerable `__serverAuth` de la sesión de `auth()`. En NextAuth v5, `auth()` obtiene la sesión a través de un `Response.json()` interno, así que esa propiedad se pierde y **todo** `/api/bff/*` respondía 401. Ahora el BFF descifra la cookie de sesión con `getToken` (`next-auth/jwt`) y `AUTH_SECRET`; el token sigue sin llegar al navegador.

**[NOTE]**
- Verificación de punta a punta (2026-12-10) con `wallet.user` contra el stack de Docker: 18/18 chequeos sobre `/api/bff/*` (saldos, movimientos, rutas por cuenta, envío, idempotencia, rechazo por saldo, 400, check y 404, billeteras con revoke, 409 y reactivate). Después de reiniciar transfer-service y consent-service, el estado vuelve a la semilla.
- Justo después de reiniciar un servicio, el gateway puede responder 502 por unos segundos (`No servers available` hasta que Eureka registra la instancia nueva).
- Rutas por cuenta (`accounts/:id/balance`, `accounts/:id/movements`) quedan disponibles en el BFF y en query-service con datos fijos, aunque la UI todavía usa los agregados.
- `GET /api/queries/accounts` sigue usando el stub `ConsentServiceClient` (lista vacía).

---

## 6. Historial de cambios

**[NOTE]**
- 1.2.0 · Bug del access token en el BFF (NextAuth v5) y resultado de la verificación de punta a punta.
- 1.1.0 · Hallazgo del bug de parseo de scopes en el `SecurityConfig` de todos los servicios.
- 1.0.0 · Plan aprobado de la Integración 1: BFF → gateway → servicios con mocks en memoria, escenarios desactivados y código demo del front conservado como código muerto.
