# Integración 0 — Análisis de mocks del front (Next.js)
**Version 1.1.0** · InterWallets · 2026-12-10

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Objetivo

**[NOTE]**
La implementación de este análisis es la Integración 1: `docs/implementation/integration-1-Full-Back-mocks.md`.

Este documento releva todos los mocks ("demo") que el front `apps/web` usa en lugar de respuestas del backend. Es la base del ticket posterior, que reemplaza cada mock por una llamada real a los servicios. En esa primera integración, los servicios pueden devolver respuestas simples mockeadas en el propio backend.

## 2. Cómo funciona hoy

**[NOTE]**
- Todas las llamadas de datos usan **MSW en el navegador**. Cada función `get*`/`request*` ejecuta `startDemoWorker()`, que se resuelve con el alias `#demo-worker` definido en `apps/web/package.json`, y luego hace `fetch` a `/api/demo/*`. Ninguna llamada pasa por Next ni por el backend.
- Existe un **BFF real** en `apps/web/app/api/bff/[...path]/route.ts`. Agrega el token de Keycloak y reenvía al gateway, pero hoy ningún componente lo usa.
- El login **ya es real** (Keycloak). `access-form.tsx` usa `signInWithKeycloak`. `signIn_mock` y su handler MSW son código muerto.

## 3. Inventario de endpoints mockeados

**[SPEC]**

| # | Dominio | Endpoint mock | Cliente | Handler MSW | Datos semilla |
|---|---|---|---|---|---|
| 1 | Sesión | `POST /api/demo/session` | `signIn_mock` en `lib/access/sign-in.ts` (**sin uso**) | `mocks/handlers/access.ts` | Usuarios y clave sintéticos fijos en el handler |
| 2 | Saldos | `GET /api/demo/balances?query=initial\|refresh` | `lib/balances/get-balances.ts` | `mocks/handlers/balances.ts` | `exampleBalances` en `lib/balances/demo-balances.ts` y un snapshot `partial` dentro del handler (Ceibo = `null`) |
| 3 | Movimientos | `GET /api/demo/movements?scenario=&retry=` | `lib/movements/get-movements.ts` | `mocks/handlers/movements.ts` | `exampleMovements` (5 movimientos) en `lib/movements/demo-movements.ts` y `scopedMovements` dentro del handler |
| 4a | Transferencias (lectura) | `GET /api/demo/transfers?scenario=` | `getTransfers` en `lib/transfers/request-transfers.ts` | `mocks/handlers/transfers.ts` | `exampleTransferHistory` en `lib/transfers/demo-transfers.ts` y `walletBalances` |
| 4b | Transferencias (envío) | `POST` con `{kind:"send", token, draft, outcome}` | `changeTransfer` | Mismo handler | Genera la referencia `IW-261201-00xx` con `nextTransferRecord` y guarda el estado en `sessionStorage` |
| 4c | Transferencias (verificar estado) | `POST` con `{kind:"check", id, outcome}` | `changeTransfer` | Mismo handler | — |
| 5a | Billeteras (listar) | `GET /api/demo/wallets?scenario=&accounts=all&refresh=` | `lib/wallets/request-wallets.ts` | `mocks/handlers/wallets.ts` | `walletProviders` (= `movementWallets`), estado en `sessionStorage` |
| 5b | Billeteras (vincular, revocar, reactivar) | `POST ?operation=&provider=&fail=` | Mismo archivo | Mismo handler | — |

### 3.1 Formas de respuesta que espera el front

**[SPEC]**
Estas formas son el contrato que el backend (o un adaptador en el BFF) tiene que respetar para que la UI no cambie:

```ts
BalanceSnapshot  = { time: string; wallets: Record<"Sauce"|"Junco"|"Ceibo", { cents: number; time: string } | null> }

MovementHistory  = { consultedAt: string; movements: Movement[]; scopedMovements?: Movement[];
                     unavailableWallets?: WalletId[] }

Movement         = { id: string; title: string; kind: "received"|"credit"|"service"|"transfer";
                     account: AccountId; destination?: AccountId; occurredAt: string /* ISO */;
                     status: "completed"|"rejected"|"pending"; cents: number }

OwnTransfer      = Movement & { kind: "transfer"; destination: AccountId; rejection?: "balance"|"provider" }
TransferSnapshot = { balances: Partial<Record<AccountId, number>>; history: OwnTransfer[] }
TransferResult   = { snapshot: TransferSnapshot; transfer: OwnTransfer }

WalletSnapshot   = { connections: { id: WalletId; status: "linked"|"revoked"; accounts: AccountId[] }[];
                     unavailable: WalletId[] }
```

## 4. Datos hardcodeados fuera de MSW

**[SPEC]**
Estos datos también hay que reemplazarlos o resolverlos:

| Qué | Dónde | Acción |
|---|---|---|
| **Catálogo de proveedores y cuentas** (Sauce/Junco/Ceibo, ids `sauce-main`, `lastFour`) | `movementWallets` en `lib/movements/demo-movements.ts` | Es el acoplamiento más grande. Los tipos `MovementAccountId`, `MovementWalletId` y `BalanceWallet` salen de este literal `as const`. Lo usan filtros, chips, formulario de transferencia y billeteras. Tiene que venir de la API y los tipos pasar a ser `string`. |
| Saldos por cuenta | `walletBalances` y `walletAccountBalance` en `lib/wallets/demo-wallets.ts` | `walletAccountBalance` tiene una regla especial para Junco. Los usan la tarjeta de billetera y el handler de transferencias. Deben venir de la API. |
| Hora de sincronización | `demoSyncTime = "10:46"` en `lib/wallets/demo-wallets.ts`, usado en `wallet-card.tsx` | Incluirla en la respuesta de billeteras o de saldos. |
| "Hoy" fijo | `demoMovementsDay = "2026-12-01"`, usado por el date picker, los rangos de 7 y 30 días y `nextTransferRecord` | Reemplazar por la fecha real. |
| Notificaciones | Array fijo en `app/(private)/_components/notification-list.tsx` y estado de leído en la cookie `iw-demo-notification` | No hay endpoint ni en el front ni en el back. Decidir si entra en esta integración. |
| Nombre de usuario | "Lucía Torres" / "Cuenta de prueba" en `app/(private)/profile/page.tsx` y en `ProfilePreview` (`profile-menu.tsx`) | Usar la sesión de Keycloak, que ya está disponible en el layout. |
| Pie "Datos simulados" | `app/(private)/layout.tsx` | Cambiar el texto. |
| Guía rápida | `app/(private)/_components/quick-guide/quick-guide.tsx` usa los `example*` mediante la prop `example` de cada vista | Dejarla con datos estáticos, porque es un tour ilustrativo y no muestra datos del usuario. Mover esos datos a `quick-guide/fixtures.ts`. |

## 5. Parámetros de URL que controlan escenarios del mock

**[SPEC]**
Estos parámetros existen solo para forzar escenarios del mock y llegan hasta la llamada a la API. Hay que eliminarlos:

- `/movements?scenario=partial|error|empty`, más `retry=1` en la API.
- `/transfers?scenario=empty|single&result=…&verification=…`. Además, el cliente manda `outcome` en el body para decidir el resultado de la transferencia.
- `/wallets?scenario=…&fail=…&demo=link-error|revoke-error|reauthorize-error`.
- `/api/demo/balances?query=initial|refresh`: la primera respuesta siempre es parcial y la del refresh siempre completa.

En la integración, `scenario`, `outcome`, `fail` y `retry` dejan de existir en el contrato. Si se necesitan escenarios para demo, que los decida el mock del backend (por ejemplo, por usuario o por simulador).

## 6. Estado del backend frente a lo que necesita el front

**[SPEC]**

| Front necesita | BFF (`/api/bff/*`) | Gateway / servicio | Estado |
|---|---|---|---|
| Listar cuentas y proveedores | `GET accounts` → `/api/queries/accounts` | query-service `QueryController`, que devuelve `Account{externalAccountId, providerCode, currency, maskedRef}` | ✅ Existe, pero la forma no coincide: no trae nombre de billetera ni alias de cuenta. |
| Saldos | `GET accounts/{id}/balance` | query-service | ❌ Falta en el servicio. Además, el front pide un **agregado**, no un saldo por cuenta. |
| Movimientos | `GET accounts/{id}/movements` | query-service | ❌ Falta. El front pide un **historial unificado** con `unavailableWallets`. |
| Historial de transferencias | — | transfer-service | ❌ Falta en el BFF y en el servicio. |
| Crear transferencia | `POST transfers` | transfer-service | ❌ Solo está el health check. |
| Consultar estado de transferencia | — | `GET /api/transfers/{id}` | ❌ Falta. |
| Billeteras: listar, vincular, revocar, reactivar | — | consent-service (`/api/consents/**`) | ❌ Falta en el BFF y en el servicio. |
| Notificaciones | — | — | ❌ No existe. |

**[NOTE]**
`plan-integracion-2-analisis.md` corresponde a otra rama y no aplica a este análisis, que parte de `main`.

## 7. Bug en el BFF

**[BUG]**
`routeFor` en `apps/web/app/api/bff/[...path]/route.ts` valida la forma del path pero devuelve **la primera ruta que coincide en método**. Resultado:

- `GET /api/bff/accounts/X/balance` y `GET /api/bff/accounts/X/movements` terminan en `/api/queries/accounts`.
- `POST /api/bff/accounts` se manda a `/api/transfers`.

Corregirlo en el ticket de integración. Lo más simple es que cada `RouteDefinition` tenga su propio `match(path)`.

## 8. Recomendaciones para el ticket de integración

**[SPEC]**
1. **Definir el contrato primero.** Recomendación: que el backend devuelva las formas de la sección 3.1. Es el menor cambio en el front y alcanza para una primera integración. La alternativa es adaptar las respuestas en el BFF o en `lib/*/get-*.ts`.
2. **Desacoplar los tipos del catálogo demo.** Pasar `movementWallets` a datos que llegan de la API. Es el refactor más invasivo y conviene hacerlo antes de cambiar los fetch.
3. **Cambiar cada cliente** (`get-balances`, `get-movements`, `request-transfers`, `request-wallets`) para que use `/api/bff/...`. Eliminar `startDemoWorker` y el alias `#demo-worker`.
4. **Ampliar la tabla `routes` del BFF**: GET y POST de transfers, GET de transfers/{id}, y las rutas de consents.
5. **Borrar** `mocks/`, `signIn_mock`, `demoSessionEndpoint`, `demoSessionCookie`, la dependencia `msw` y `public/mockServiceWorker.js`.
6. **Mocks del backend**: en query-service, transfer-service y consent-service, devolver respuestas fijas con datos equivalentes a los `example*` actuales, para que la UI se vea igual.

## 9. Historial de cambios

**[NOTE]**
- 1.1.0 · Enlace a la Integración 1 y descarte de la duda sobre `plan-integracion-2-analisis.md` (otra rama).
- 1.0.0 · Relevamiento inicial de mocks del front para la Integración 0.
