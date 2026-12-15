# Plan de implementación — Integración 3: lecturas reales desde los simuladores
**Version 1.1.0** · InterWallets · 2026-12-10

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 0. Estado

**[NOTE]**
Reemplazado por el [plan completo](integration-3-full-plan.md) (opción C) el 2026-12-12. Contraste con el código:
- **Hecho de otra forma:**
  - el endpoint de lectura es `/internal/integration/...`, no `/api/integration/...`, y el gateway no lo enruta;
  - la correspondencia billetera → cuenta sale de consent-service, no de configuración en query-service (Fase 4);
  - Sauce, Junco y Ceibo pasaron a «Simulador A» y «Simulador B».
- **Hecho:** lecturas de saldo y movimientos de sim-a y sim-b, 404 como cuenta inexistente, cliente real en query-service.
- **No hecho:**
  - `accounts()` de los adaptadores, porque las cuentas salen de consent-service;
  - sim-c, que queda para OE7;
  - la autenticación de los simuladores (`auth_mode`).
- **§10:** los valores de las semillas (A-0001 = 58400.00 ARS, B10001 en ARS) venían de la V3 de la rama `integration/balances`, que no está en `main`. Las semillas de `main` son A-0001 = 1250.75 ARS y B10001 en USD.

## 1. Objetivo

**[SPEC]**
Que el front muestre saldos y movimientos leídos de los simuladores en lugar de los datos fijos de `MockQueryFixtures`. Se empieza solo por **sim-a** (cuentas, saldo y movimientos). sim-b y sim-c quedan para una etapa posterior.

## 2. Estado actual

**[NOTE]**
Los simuladores están levantados y responden, pero **ningún servicio de la app los llama**. La cadena que usa el front es:

```text
web (BFF) → api-gateway → query-service → integration-service → sim-a / sim-b / sim-c
```

Se corta en cuatro puntos:

| # | Dónde | Qué pasa hoy |
|---|---|---|
| 1 | `query-service` · `QueryController` | `balances`, `movements` y las rutas por cuenta responden desde `MockQueryFixtures` (datos en memoria). |
| 2 | `query-service` · `IntegrationServiceClient` | Stub: devuelve listas vacías (TODO). Nadie lo usa. |
| 3 | `integration-service` · capa `api` | **No existe ningún endpoint de lectura.** Solo `HealthSecuredController`. Aunque los adaptadores funcionaran, no hay forma de pedirles datos desde afuera. |
| 4 | `integration-service` · `SimAProviderAdapter` (y B, C) | Cada método devuelve `List.of()` o un error `NOT_IMPLEMENTED` (TODO). |

Además, `ConsentServiceClient` (query-service) también es un stub vacío: hoy query-service no sabe qué cuentas tiene vinculadas cada usuario.

**[NOTE]**
Lo que ya está listo y se reutiliza:
- `compose.yml` (raíz) define `sim-a`, `sim-b` y `sim-c` bajo el perfil `sims` y le pasa a integration-service `SIM_A_URL=http://sim-a:9001` (y B, C).
- `integration-service/application.yml` ya tiene `app.providers.sim-a.base-url` y `resilience-instance`, y las instancias `resilience4j` `sim-a|b|c` (retry y circuit breaker; los bloques `timelimiter` y `bulkhead`, que no tenían efecto, se quitaron en la etapa 3 — BP-12).
- `ProviderAdapter` (puerto) y `ProviderAdapterRegistry` ya resuelven el adaptador por código de proveedor.
- `common-model` ya define `Account`, `Balance` y `Movement`.
- `query-service` ya incluye `spring-cloud-starter-loadbalancer` para llamar a `lb://integration-service`.

## 3. Hecho: Fase 0 — simuladores levantados

**[SPEC]**
- `docker compose --profile sims up -d sim-a sim-b sim-c` desde la raíz.
- Verificado el 2026-12-10: health `UP` en 9101, 9102 y 9103. El listado, el saldo y los movimientos responden 200 y una cuenta inexistente responde 404 en los tres.
- No se cambió código.

## 4. Fase 1 — Adaptador real de sim-a (integration-service)

**[SPEC]**
- `SimAProviderAdapter`: reemplazar los TODOs de **lectura** por llamadas `RestClient` a `app.providers.sim-a.base-url`:
  - `accounts` → `GET /accounts?offset=&limit=`, recorrer páginas hasta `total`, mapear a `Account` (`maskedRef` a partir de `accountId`).
  - `balances` → `GET /accounts/{id}/balance`, mapear `available` (string decimal) a `Balance(type=AVAILABLE)` y `updatedAt` a `Instant`.
  - `movements` → `GET /accounts/{id}/movements?from=&to=`, mapear `direction` `DEBIT`/`CREDIT` a `MovementDirection`.
- Envolver solo las lecturas con la instancia de resiliencia `sim-a`. Débito y crédito quedan como están (fuera de alcance).
- `ProviderAdapterConfiguration`: construir el adaptador con un `RestClient` configurado con la `base-url`, en lugar de `new SimAProviderAdapter()`.
- Un 404 del simulador se traduce a "cuenta inexistente", no a un error genérico.
- Test con `MockRestServiceServer` o WireMock para el mapeo de los tres payloads.

## 5. Fase 2 — Endpoint de lectura en integration-service

**[SPEC]**
- Nuevo controller en `integration/api` (protegido por JWT, igual que el resto):
  - `GET /api/integration/providers/{providerCode}/accounts/{accountId}/balances` → `List<Balance>`
  - `GET /api/integration/providers/{providerCode}/accounts/{accountId}/movements?from=&to=` → `List<Movement>`
- Resuelve el adaptador con `ProviderAdapterRegistry`. Responde 404 si el proveedor o la cuenta no existen y 503 si el proveedor no responde.
- Verificable sin front: `curl` con un token de Keycloak contra `localhost:8084`.

## 6. Fase 3 — Cliente real en query-service

**[SPEC]**
- `IntegrationServiceClient`: `RestClient` con `@LoadBalanced` hacia `lb://integration-service`, propagando el Bearer entrante y el correlation id.
- Firma: `balances(providerCode, accountId)` y `movements(providerCode, accountId)`.

## 7. Fase 4 — QueryController usa datos reales para Sauce

**[SPEC]**
- Mientras consent-service siga siendo mock, la correspondencia billetera → proveedor/cuenta vive en configuración de query-service, por ejemplo:

```yaml
app:
  wallets:
    Sauce: { provider: sim-a, accounts: { sauce-main: A-0001 } }
```

- `balances`: la entrada `Sauce` sale de sim-a (convertir `BigDecimal` a centavos `long`). Si sim-a no responde, `Sauce` va en `null`, que el front ya interpreta como "el proveedor no respondió". Junco y Ceibo siguen saliendo del mock.
- `movements`: los movimientos de `sauce-main` salen de sim-a y se mapean al `Movement` del front (`kind`, `status=completed`, `cents` con signo según `direction`). El resto sigue saliendo del mock.
- El código mock que se reemplaza **no se borra**: se comenta con los marcadores `⚠️ MOCK` / `[ESCENARIO-DESACTIVADO]` que ya usa el repo, para poder volver a la demo.

## 8. Fase 5 — sim-b y sim-c (posterior)

**[SPEC]**
Repetir las fases 1 y 4 para cada uno, cuidando las diferencias de contrato:
- **sim-b:** ruta `/v1/wallets`, montos en unidades menores (`ledger_minor`), fechas en epoch ms, paginación por `next_cursor`, saldo `LEDGER`.
- **sim-c:** ruta `/api/cuentas`, campos en español, fechas `dd/MM/yyyy`, montos como string sin decimales.

Cuando las tres estén conectadas, `MockQueryFixtures` queda completo como respaldo comentado.

## 9. Verificación por fase

**[SPEC]**

| Fase | Cómo se verifica |
|---|---|
| 1 | Test de mapeo del adaptador en verde (`./gradlew :backend:integration-service:test`). |
| 2 | `curl -H "Authorization: Bearer <token>" localhost:8084/api/integration/providers/sim-a/accounts/A-0001/balances` devuelve el saldo de sim-a. |
| 3 | Test de query-service con integration-service simulado. |
| 4 | En el front, Sauce muestra el saldo de sim-a. Al cambiar el saldo en sim-a (`POST /accounts/A-0001/credit`) y refrescar, el front cambia. Si se detiene sim-a (`docker compose stop sim-a`), Sauce aparece como "sin respuesta" y el resto sigue funcionando. |

## 10. Pendientes y riesgos

**[?]**
- Los datos sembrados en los simuladores parecen alineados a propósito con los mocks del front: sim-a A-0001 = 58400.00 ARS = Sauce (`5_840_000` centavos), y sim-b B10001 = 34400.00 ARS = Junco principal + ahorros. Confirmar que la correspondencia es **Sauce → sim-a, Junco → sim-b, Ceibo → sim-c**. Para sim-c (10001 = 152000 EUR) no hay coincidencia con Ceibo (3_260_000 ARS).
- En sim-b, la cuenta B10001 figura en ARS pero sus movimientos siguen en USD. Hay que revisarlo antes de la Fase 5.
- `ConsentServiceClient` sigue siendo un stub. La correspondencia por configuración de la Fase 4 es transitoria hasta que consent-service devuelva las cuentas vinculadas reales.
- La seed de `provider_capability` declara `auth_mode` OAUTH2/API_KEY/HMAC, pero los simuladores hoy no exigen autenticación. No se implementa en esta etapa.

## 11. Historial de cambios

**[NOTE]**
- 1.1.0 · Estado: reemplazado por el plan completo; contraste con el código y origen de los valores de §10.
- 1.0.0 · Plan inicial: Fase 0 completada y fases 1 a 5 definidas.
