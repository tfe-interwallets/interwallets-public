# Plan completo — Integración 3, opción C: lecturas reales consent → query → integration → simuladores
**Version 1.3.0** · InterWallets · 2026-12-12

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como el plan aprobado. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como decisión pendiente. Base: [análisis front / simuladores / especificación](integration-3-front-simulators-spec-analysis.md) y [especificación 01–09](../../specification/README.md). Reemplaza las fases 1–5 de [integration-3-real-provider-reads](integration-3-real-provider-reads.md), que se conserva como antecedente. Estado de lo construido frente a la especificación: [análisis de brechas](integration-3-requirements-gap-analysis.md).

---

## Contexto

**[SPEC]**
consent-service ya es persistente, pero el front sigue con su mock (`/api/consents/wallets`). query-service responde datos fijos (`MockQueryFixtures`) y los adaptadores de integration-service son stubs. El objetivo es un **build rápido** que integre consent, integration y query, para que el deploy muestre una interacción real de punta a punta:

1. En Billeteras se vincula un proveedor (consent real).
2. Saldos y Movimientos muestran los datos del simulador (query → consent + integration → sim).
3. Al revocar, esas cuentas desaparecen.
4. Si un simulador se cae, la consulta queda parcial (RF-18).

Decisiones tomadas (ver [integration-3-front-simulators-spec-analysis.md](integration-3-front-simulators-spec-analysis.md)):
- **Opción C**: la lista de proveedores sigue fija en el front, pero solo como **configuración** (color por proveedor). Las cuentas, la moneda, el tipo de saldo y los importes vienen del backend. Se cumple RF-09/10/11/34; agregar un proveedor es una fila de configuración (RNF-25).
- **Seeds como están** (ARS/USD/EUR, sim-b `LEDGER`). Se puede pasar a seeds simplificados con una migración `V3__` antes del piloto.
- **Nombre visible = el que devuelve el backend** ("Simulador A"…). La configuración del front solo define el color, con un color neutro para proveedores desconocidos.
- **sim-c queda afuera hasta OE7**: el build integra sim-a y sim-b. sim-c se comenta, sin borrarlo, con el marcador `[OE7-EXTENSION]` en consent y en la configuración del front. Después del build se etiqueta la versión de referencia (B-22).
- **Transferencias queda en modo demo** (catálogo Sauce/Junco/Ceibo + mock de transfer-service). Sus tipos legacy se conservan.
- Convenciones del repo: los mocks y escenarios se comentan o quedan detrás de un flag, nunca se borran (`⚠️ MOCK`, `[ESCENARIO-DESACTIVADO]`, `[MOCK-DEMO-INACTIVO]`). Documentación en español con formato HADS; nombres de archivo en inglés.

## Fase 0 — Documentación

- Copiar este plan a `interwallets/docs/implementation/integration-3-option-c-plan.md` (HADS). Desde el 2026-12-12 es `query-and-integration-ms-build1/integration-3-full-plan.md`.
- Actualizar `integration-3-front-simulators-spec-analysis.md`:
  - §9: los conflictos de merge de consent ya están resueltos (verificado: no quedan marcadores; el último commit es 89d0a14).
  - §6–7: las opciones son en realidad dos ejes (código: dinámico o configuración; datos: seeds como están o simplificados).
  - Registrar las decisiones de arriba.

## Fase 1 — Contrato (se define antes de tocar código)

Importes en **centavos (`long`)** para monedas de 2 decimales (ARS, USD, EUR). Instantes ISO-8601. Los ids de cuenta que ve el front son el **UUID de `linked_account` de consent**, nunca el número de cuenta del proveedor (RNF-41).

**`GET /api/queries/balances`**
```json
{ "consultedAt": "…",
  "providers": [{ "providerId": "sim-a", "name": "Simulador A", "status": "ok|unavailable",
    "accounts": [{ "accountId": "uuid", "maskedRef": "****0001", "currency": "ARS",
      "balanceType": "AVAILABLE|LEDGER|null", "cents": 125075, "updatedAt": "…|null", "stale": false }] }],
  "totals": [{ "currency": "ARS", "balanceType": "AVAILABLE", "cents": 125075, "complete": true }] }
```
- Si un proveedor no responde, sus cuentas llegan con `cents: null` (nunca 0).
- Cada total agrupa por moneda y tipo de saldo (RF-10).
- `complete=false` en todos los totales de una moneda si alguna cuenta de esa moneda quedó sin dato.
- `stale` se calcula con el umbral `app.query.stale-after` (por defecto PT24H; queda abierto como [?] D-03).

**`GET /api/queries/movements`**
```json
{ "consultedAt": "…",
  "accounts": [{ "accountId": "uuid", "providerId": "sim-a", "providerName": "Simulador A", "maskedRef": "****0001", "currency": "ARS" }],
  "movements": [{ "id": "xicCqRAWlTp7NSXteYOYSx8TbEj5c_EwnZwlFUdrN3c", "accountId": "uuid", "title": "Depósito", "kind": "credit|debit",
    "status": "completed", "occurredAt": "…", "cents": 50000, "currency": "ARS" }],
  "unavailableProviders": ["sim-b"] }
```
- `cents` lleva signo según la dirección del movimiento.
- Orden: fecha descendente y después id ([?] D-02, provisional).
- Parámetros opcionales `from` y `to` (instantes ISO-8601, inclusivos): se propagan a integration-service y al proveedor; un rango invertido responde 400 sin consultar.
- Tope `app.query.max-movements` (2000 por defecto): si el historial consolidado lo supera, se recortan los más antiguos. No agrega ningún campo a la respuesta (BP-05).

**Billeteras**: se usa el contrato existente de consent `GET /api/consent/providers` (`ProvidersResponse`), con los ajustes de la Fase 2.

Implementación del contrato:
- Records Java v2 en `query-service/.../api/QueryResponses.java`. Las formas de Integración 1 quedan comentadas como `[MOCK-INTEGRACION-1]`.
- Tipos TS nuevos en `apps/web/lib/{balances,movements,wallets}/types.ts`.
- Documentarlo en el plan copiado (Fase 0).

## Fase 2 — consent-service (ajustes chicos)

- **Endpoint interno** `/internal/consent/accounts`: devolver un DTO propio `InternalAccountView(id, externalAccountId, providerCode, providerName, currency, maskedRef)` en `api/internal`, en lugar de `common.model.Account`. Hace falta para que query exponga el UUID de la cuenta vinculada y el nombre del proveedor. `common-model` no se toca, porque lo usan los adaptadores.
- **P5 del `ConsentProviderController`** (el TODO pide hacerlo *antes* de migrar la web):
  - revocar con `DELETE /{id}/link`;
  - renovar con `POST /{id}/link/renew`;
  - vincular responde 201 si crea el vínculo y 200 si ya existía.
- **sim-c**: comentar su entrada en `infrastructure/catalog/ProviderCatalog.java` con `[OE7-EXTENSION]` y ajustar `ProviderCatalogTests`.
- Actualizar `ConsentProviderApiTests` (usar el patrón existente: `support/TestJwt`, Testcontainers, `MutableClock`).

## Fase 3 — query-service: mock con el contrato v2 (detrás de un flag)

- Reescribir `infrastructure/mock/MockQueryFixtures.java` con la forma v2:
  - datos de varias monedas (alineados con los seeds de sim-a y sim-b) e ids sintéticos;
  - un proveedor `LEDGER`;
  - el código de Integración 1 queda comentado.
- Flag `app.query.mock-enabled` (`QUERY_MOCK_ENABLED`): durante la Fase 4 vale `true`; después de la Fase 6 pasa a `false`.
- `QueryController.accounts`: quitar `UUID.fromString(jwt.getSubject())`; el `sub` se usa como `String`.

## Fase 4 — Front (contra el mock v2 de query y consent real)

1. **Configuración de proveedores** (`lib/providers/provider-style.ts`):
   - `{ "sim-a": "bg-success", "sim-b": "bg-accent" }` y `// [OE7-EXTENSION] "sim-c": …`;
   - `providerStyle(id)` devuelve un color neutro como fallback;
   - el avatar usa la inicial del nombre que manda el backend.
2. **Formato de importes**: `formatMoney(cents, currency)` en `lib/money.ts` (Intl con moneda). `formatBalance` se conserva para Transferencias. `animated-balance.tsx` recibe un prop `currency` opcional (por defecto ARS).
3. **Saldos** (`balances-view.tsx`, `balance-summary.tsx`, `wallet-balances.tsx`):
   - Iteran `snapshot.providers`, no `balanceWallets`.
   - El resumen muestra los totales por moneda y tipo: el primero grande y los demás en líneas más chicas.
   - Muestra "N de M billeteras incluidas", con M = proveedores vinculados.
   - Los avisos de "X no respondió" y "X respondió" son genéricos, comparando la lista de no disponibles con el snapshot anterior. Esto reemplaza `ceiboRecovered`, que queda comentado.
   - Cada cuenta muestra moneda, tipo de saldo ("Disponible" o "Contable"), fecha de actualización real (ya no "Hoy" fijo) y la etiqueta "Dato antiguo" si `stale` es verdadero.
   - Se quita el texto fijo "Pesos argentinos (ARS)".
4. **Movimientos** (`movements-view.tsx`, `movements-list.tsx`, `movement-detail.tsx`, `movements-filters.tsx`, `lib/movements/movement-filters.ts`):
   - Se crea un view model `MovementRow` (`id, title, kind, status, occurredAt, cents, currency, providerId, providerName, accountLabel, destinationLabel?`). La lista y el detalle renderizan filas.
   - Movimientos mapea el contrato v2 a filas.
   - **Transferencias mapea sus datos legacy a filas** con un adaptador en `lib/transfers/` que usa `movementAccount`. Así sigue funcionando sin cambios visibles.
   - Los filtros y chips reciben `accountOptions` por prop. Movimientos los arma desde `history.accounts`, agrupados por proveedor; Transferencias desde el catálogo legacy.
   - `MovementFilters.accounts` y `wallets` pasan a ser `string[]`.
   - Se agrega el kind `debit` (etiqueta "Débito").
   - Se quitan "Importes en ARS" / "Importe (ARS)" y la condición fija `junco-savings`, que queda comentada.
5. **Billeteras** (`wallets-view.tsx`, `wallet-card.tsx`, `wallet-dialog.tsx`, `lib/wallets/request-wallets.ts`):
   - Datos: `GET providers` (consent) + `GET balances` (query), unidos por `accountId`.
   - Estados: `not_linked`, `linked`, `expired` ("Permiso vencido" + "Renovar") y `revoked` ("Vincular de nuevo", que reemplaza "Reactivar").
   - Operaciones: link (POST), revoke (DELETE) y renew (POST). Después de cada operación se vuelve a pedir la lista.
   - Se muestra el `expiresAt` real, en lugar del fijo "8 dic 2026 10:46".
   - Las llamadas a `/api/consents/wallets` quedan comentadas como `[MOCK-DEMO-INACTIVO]`.
6. **BFF**:
   - `lib/server/bff-routes.ts`: se agrega el método `DELETE` y las rutas `providers`, `providers/:id/link` (POST y DELETE) y `providers/:id/link/renew`. Las rutas `wallets` quedan comentadas.
   - `app/api/bff/[...path]/route.ts`: exportar `DELETE`.
   - Actualizar `bff-routes.test.ts`.
7. **Guía rápida** (`quick-guide.tsx`): fixtures de ejemplo con la forma v2 (`lib/*/example-*.ts`). Las de Transferencias siguen siendo las legacy.
8. **Tests unitarios** (vitest corre en entorno node y sin el alias `@/`, así que se usan imports relativos): totales y cobertura, mapeo v2 → `MovementRow`, `getMovementScope` con `accountOptions`.

## Fase 5 — integration-service: adaptadores reales de sim-a y sim-b (solo lecturas)

- `ProviderAdapterConfiguration`: construir cada adaptador con un `RestClient` (`base-url` de `app.providers.<code>`) y timeouts de conexión y lectura configurables (`connect-timeout: PT1S`, `read-timeout: PT2S`; provisionales, D-16).
- **`SimAProviderAdapter`**:
  - `GET /accounts/{id}/balance`: `available` (string con 4 decimales) → `Balance(AVAILABLE)`.
  - `GET /accounts/{id}/movements`: recorrer las páginas por offset hasta que llegue una página incompleta; `direction` → `MovementDirection`.
- **`SimBProviderAdapter`**:
  - `GET /v1/wallets/{acct}/balance`: `ledger_minor` → `Balance(LEDGER)`; `as_of` en epoch ms.
  - `GET /v1/wallets/{acct}/movements`: recorrer con `next_cursor`; `kind` D/C; `posted_ms`.
- **Validación (RNF-40, T-11)**:
  - campos obligatorios presentes, moneda `^[A-Z]{3}$`, importe parseable y no negativo en saldos, tamaño máximo de página;
  - si algo no cumple, se lanza la excepción `MalformedProviderResponse`.
- **sim-c** queda como stub, sin cambios.
- **Endpoints internos** (el gateway ya deniega `/internal/**`):
  - `GET /internal/integration/providers/{code}/accounts/{accountId}/balances` → `List<Balance>`;
  - `GET /internal/integration/providers/{code}/accounts/{accountId}/movements?from&to` → `List<Movement>`;
  - autorización con `@PreAuthorize("hasAuthority('SCOPE_accounts:read')")`, el patrón actual de common-security;
  - errores: proveedor o cuenta desconocidos → 404; timeout, 5xx o circuito abierto → 503 con cuerpo `ProviderError`; respuesta mal formada → 502.
- **Resiliencia solo en lecturas**: decorar programáticamente con las instancias `sim-a` y `sim-b` (circuit breaker, retry y bulkhead). **Verificar** que `spring-cloud-starter-circuitbreaker-resilience4j` registre esas instancias desde `resilience4j.*` del `application.yml`; si no las registra, agregar `resilience4j-spring-boot3`.
- **Tests**: mapeo y paginación de los dos adaptadores con `MockRestServiceServer`; un caso mal formado; un test del controller con el patrón de JWT firmado + `HttpClient` de `IntegrationServiceApplicationTests`.

## Fase 6 — query-service: clientes reales y composición

- Bean `@LoadBalanced RestClient.Builder` (ya está la dependencia `spring-cloud-starter-loadbalancer`). Un interceptor propaga el `Authorization: Bearer` del usuario y el `X-Correlation-Id` entrante.
- `ConsentServiceClient.activeAccounts(token, "READ")` → `lb://consent-service/internal/consent/accounts`.
- `IntegrationServiceClient.balances` / `movements` → `lb://integration-service/internal/integration/...`.
- **Servicios de aplicación** `BalanceQueryService` y `MovementQueryService` en `query/application`:
  - una llamada por cuenta **en paralelo**, con un `Executors.newVirtualThreadPerTaskExecutor()`;
  - el token se captura antes de lanzar las tareas, porque el `SecurityContext` no se propaga a los hilos virtuales;
  - **plazo total de 3,5 s**: el circuit breaker del gateway corta a los 5 s y el BFF a los 10 s. Lo que no llegue en ese plazo, más los 503 y 502, marca al proveedor como `unavailable`;
  - después arman los totales, la cobertura y el flag `stale`.
- `QueryController` usa los servicios reales cuando `app.query.mock-enabled=false`, y el mock v2 cuando vale `true`. Se mantienen las dos implementaciones detrás del switch.
- **Tests**: unitarios de composición, con los clientes reemplazados por stubs (cobertura completa, un proveedor caído, monedas y tipos mezclados, cuenta sin dato → `null`, nunca 0); `QuerySecurityTests` sigue en verde.

## Fase 7 — Despliegue y cierre

- `interwallets/compose.yml` y `interwallets/deploy/compose.yml`: `CONSENT_MOCK_ENABLED=false` en consent y `QUERY_MOCK_ENABLED=false` en query. Documentarlos en `.env.example` y en `docs/local-development.md`.
- Local: `docker compose --profile sims up`. En `deploy/`, los simuladores ya arrancan siempre.
- Etiqueta de versión de referencia para OE7 (sim-a + sim-b): se crea **cuando el usuario lo pida**. Después, un plan aparte para agregar sim-c, con el diff registrado.

## Avance

**[NOTE]**
- Fases 0–4 hechas (2026-12-12).
  - consent-service: 30 tests en verde.
  - query-service, con el mock v2: 10 tests en verde.
  - Web: 22 tests; lint, typecheck y build en verde.
- Desvío de la Fase 4: no se creó un view model `MovementRow`. Los componentes de movimientos reciben un `AccountCatalog` por prop:
  - Movimientos lo arma con `catalogFromAccounts(history.accounts)`;
  - Transferencias le pasa el catálogo legacy `movementWallets`.
- Billeteras:
  - Vincular de nuevo un proveedor revocado usa `link`; renovar un permiso vencido usa `renew`.
  - Si query-service no responde, los vínculos se siguen mostrando y los importes aparecen como «Desconocido».
- Fase 5 hecha (integration-service, 18 tests):
  - adaptadores HTTP de sim-a (offset) y sim-b (cursor, filtro de fechas en el adaptador), con validación RNF-40;
  - endpoints `/internal/integration/providers/{code}/accounts/{id}/balances|movements`, con errores 404/503/502 y cuerpo `ProviderError`;
  - el retry y el circuit breaker decoran solo las lecturas (`ResilientProviderAdapter`).
  - Verificado: `resilience4j-spring-boot3` llega como transitiva y registra las instancias de `resilience4j.*`. `resilience4j-bulkhead` no está en el classpath, así que el bulkhead de la configuración no se aplica [?].
- Fase 6 hecha (query-service, 18 tests):
  - `RemoteQueryReader` lee en paralelo con hilos virtuales, con un plazo de `app.query.budget` (PT3.5S); `QueryReader` recibe un `CallContext` (token + `X-Correlation-Id`);
  - si consent-service no responde, la consulta entera devuelve 503; si un proveedor falla, la consulta queda parcial;
  - `QUERY_MOCK_ENABLED` pasa a `false` por defecto.
- Fase 7 hecha:
  - `CONSENT_MOCK_ENABLED` y `QUERY_MOCK_ENABLED` quedan en `false` en los dos compose, en `deploy/.env.example` y en `docs/local-development.md`;
  - prueba de punta a punta con sim-a y sim-b hecha por el equipo (2026-12-12);
  - la etiqueta OE7 se crea cuando se pida.
- Cierre del incremento 1 (2026-12-12), en el [análisis de brechas §7](integration-3-requirements-gap-analysis.md#7-cierre-del-incremento-1):
  - orden de movimientos por instante, después cuenta e id (`MovementOrder`), y día de Buenos Aires en los filtros de la web;
  - semillas de sim-a y sim-b con fechas relativas (`V3__relative_seed_dates.sql`);
  - `/sim-admin` con parámetros opcionales (`@Nullable`) y `Content-Type: application/json`;
  - hay que reconstruir web, query-service, sim-a y sim-b antes de repetir la prueba de punta a punta.

## Estado frente al código

**[SPEC]**
Contraste del 2026-12-12 entre cada fase y el repositorio.

| Fase | Estado | Desvíos o faltantes |
| --- | --- | --- |
| 0 · Documentación | Hecha | — |
| 1 · Contrato v2 | Hecha | Orden: instante descendente, después cuenta e id (el plan decía fecha e id). Registrado en D-02 y U-17 |
| 2 · consent-service | Hecha | — (`InternalAccountView`, `DELETE /{id}/link`, `POST /{id}/link/renew`, 201/200, sim-c comentado) |
| 3 · Mock v2 de query | Hecha | — (`QUERY_MOCK_ENABLED`, `sub` como `String`) |
| 4 · Front | Hecha | Sin `MovementRow`: los componentes reciben un `AccountCatalog`. `provider-style.ts` conserva los colores legacy `sauce`/`junco`/`ceibo` para Transferencias |
| 5 · integration-service | Hecha, salvo el bulkhead | `resilience4j-bulkhead` no está en el classpath [?]. `accounts()` de los adaptadores sigue vacío: las cuentas salen del catálogo de consent-service (excepción a RF-33). sim-c sigue como stub |
| 6 · query-service real | Hecha | `RemoteQueryReader` detrás de `QueryReader`, en lugar de `BalanceQueryService` y `MovementQueryService`. Las cabeceras se pasan por `CallContext` y `DownstreamHeaders`, no por un interceptor. Los clientes no tienen tests propios (RNF-29) |
| 7 · Despliegue y cierre | Hecha, salvo la etiqueta | Falta la etiqueta de la versión de referencia para OE7 (B-22) |

**[NOTE]**
Verificación pendiente: el punto 2 (`/internal/**` denegado por el gateway, 403/404) no se probó a mano después del build. Los cambios del cierre del incremento 1 todavía no pasaron por una prueba de punta a punta.

## Archivos críticos

- **Back**:
  - `query-service/.../api/{QueryController,QueryResponses}.java`, `infrastructure/client/*`, `infrastructure/mock/MockQueryFixtures.java`, `application/*` (nuevo).
  - `integration-service/.../domain/port/Sim{A,B}ProviderAdapter.java`, `infrastructure/adapter/ProviderAdapterConfiguration.java`, `api/*` (nuevo controller interno), `application.yml`.
  - `consent-service/.../api/internal/InternalConsentController.java`, `api/provider/ConsentProviderController.java`, `infrastructure/catalog/ProviderCatalog.java`.
- **Front**:
  - `lib/server/bff-routes.ts`, `app/api/bff/[...path]/route.ts`.
  - `lib/{balances,movements,wallets,providers}/*`, `lib/money.ts`.
  - Componentes de `app/(private)/{balances,movements,wallets}/_components/*`, `app/(private)/_components/animated-balance.tsx`, `quick-guide/quick-guide.tsx`, y el adaptador de filas en `lib/transfers/`.
- **Despliegue**: `compose.yml`, `deploy/compose.yml`, `.env.example`.

## Verificación

1. **Por módulo**:
   - `./gradlew :backend:consent-service:test :backend:integration-service:test :backend:query-service:test`;
   - `pnpm test:web`, `pnpm lint`, `pnpm typecheck`, `pnpm format:check`, `pnpm build`.
2. **Sin front**: con un token de Keycloak, `curl` contra `localhost:8084/internal/integration/providers/sim-a/accounts/A-0001/balances` (directo, no por el gateway) devuelve 1250.75 ARS. Por el gateway, `/internal/**` → 403/404.
3. **De punta a punta** (`docker compose --profile sims up`, logueado en la web):
   - Billeteras: vincular sim-a. Saldos muestra A-0001 $1.250,75 ARS y A-0002 US$480 en **totales separados**; Movimientos muestra A-MOV-0001…0005 con su moneda.
   - Vincular sim-b. El USD contable (LEDGER) de sim-b **no se suma** al USD disponible de sim-a.
   - Revocar sim-b: sus cuentas desaparecen de Saldos y Movimientos.
   - `POST localhost:9102/sim-admin?down=true`: sim-b aparece como "no respondió", sus importes como desconocidos (no $0) y el total en USD como parcial. Con `down=false`, el aviso "respondió".
   - `latencyMs=4000` en sim-a: la página responde en menos de 5 s y marca a sim-a como no disponible (sin 502 ni 504 del BFF).
   - `staleData=true`: aparece la etiqueta "Dato antiguo".
   - En el entorno local con los simuladores de Integración 4, enviar `POST http://localhost:9001/accounts/A-0001/credit` con `X-Holder: customer-1`, `Content-Type: application/json` y cuerpo `{"amount":100.00,"currency":"ARS","reference":"d48f48cc-0b92-4970-9709-d87dfa6a702d"}`. Refrescar y comprobar el aumento de ARS 100. Repetir la misma referencia no vuelve a acreditar. Usar un UUID nuevo para otra prueba. Ver el [contrato de simuladores](../transfer-ms-build1/integration-4-integration-design.md#contrato-de-simuladores).
   - Vencimiento: con `CONSENT_TTL=PT2M`, a los 2 minutos sim-a figura como vencido y sus cuentas salen de Saldos; "Renovar" las vuelve a mostrar.
   - Transferencias y guía rápida siguen funcionando como antes.

## Riesgos y pendientes

- Todos los usuarios ven las mismas cuentas: falta la correspondencia entre usuario de Keycloak y titular del simulador. Se mantiene igual que hoy.
- ~~Las fechas de los seeds (2026-01/02) van a figurar como "Dato antiguo" con el umbral de 24 h.~~ Resuelto el 2026-12-12: semillas con fechas relativas ([análisis de brechas §7.3](integration-3-requirements-gap-analysis.md#7-cierre-del-incremento-1)).
- ~~El binding de `resilience4j.*` depende de la dependencia que se use.~~ Verificado en la Fase 5: lo registra `resilience4j-spring-boot3`. Sigue faltando el bulkhead.
- Con los perfiles `retry` y `full`, una lectura puede tardar más que el plazo de 3,5 s de query-service (OE6, D-16).
- La autorización por objeto en integration se apoya en que solo query la llama con cuentas que vienen de consent. El endpoint no es público.
- Monedas de 2 decimales únicamente: los centavos son `long`.

## Historial de cambios

**[NOTE]**
- 1.3.0 · Renombrado a `integration-3-full-plan.md` (plan original completo) y movido a `query-and-integration-ms-build1/`. Avance: prueba de punta a punta y cierre del incremento 1. Nueva sección «Estado frente al código». Riesgos de semillas y binding resueltos. Reemplaza las versiones 1.3.0 y 1.4.0 de la copia anterior, que no llegaron a la carpeta nueva.
- 1.2.0 · Avance: fases 5–7 implementadas; bulkhead sin dependencia [?].
- 1.1.0 · Avance: fases 0–4 implementadas; nota sobre el catálogo de cuentas por prop.
- 1.0.0 · Plan aprobado: opción C, seeds como están, nombres del backend, sim-c fuera hasta OE7.

## Saldos parciales por respuesta incompleta (OE6)

**[SPEC]**
Cuando falta un campo obligatorio, integración devuelve HTTP 502 con tipo `urn:interwallets:integration:incomplete_response`. Consultas conserva `status: "unavailable"` y añade `reason: "incomplete_response"` al proveedor si la lectura devolvió una lista vacía o esta causa concreta. Si además hubo indisponibilidad en otra cuenta del mismo proveedor, prevalece la indisponibilidad. La ausencia de `reason` mantiene el contrato anterior. Los importes desconocidos siguen siendo nulos. El cliente muestra la causa sin presentar mensajes internos.

```json
{"providerId":"sim-b","name":"Simulador B","status":"unavailable","reason":"incomplete_response","accounts":[{"accountId":"synthetic","maskedRef":"****0001","currency":"USD","balanceType":null,"cents":null,"updatedAt":null,"stale":false}]}
```
