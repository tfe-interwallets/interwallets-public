# Mapeo de los contratos de proveedor al modelo común (RF-35)
**Version 1.1.0** · InterWallets · 2026-12-12

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como la correspondencia vigente entre cada campo de proveedor, el modelo común (`common-model`) y el contrato v2 que query-service entrega a la web. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente. Si cambia un adaptador, un simulador o el contrato v2, actualizá este documento en el mismo cambio (RNF-26).

---

## 1. Recorrido de los datos

**[NOTE]**
- **simulador → adaptador** (integration-service): valida (RNF-40) y traduce el contrato propio a `Balance` y `Movement` de `common-model`.
- **adaptador → query-service**: los recibe por `/internal/integration/providers/{code}/accounts/{accountId}/balances|movements`.
- **query-service → web**: arma el contrato v2. Usa el UUID de `linked_account` que le da consent-service en lugar del número de cuenta del proveedor (RNF-41).

Código:
- `SimAProviderAdapter` y `SimBProviderAdapter` (`integration-service/.../domain/port`);
- `RemoteQueryReader` (`query-service/.../application`).

## 2. Reglas comunes

**[SPEC]**
| Regla | Aplicación |
| --- | --- |
| Moneda | Código ISO 4217 en mayúsculas (`^[A-Z]{3}$`) y conocido por la JDK. Si no cumple, la respuesta es mal formada. |
| Importe en el modelo común | `BigDecimal` positivo o cero, sin signo: la dirección va aparte (`MovementDirection`). |
| Importe en el contrato v2 | Unidad menor de la moneda (`long`, centavos en ARS, USD y EUR), redondeada con HALF_EVEN. Los movimientos llevan signo: negativo para débito. |
| Instantes | `Instant` UTC en el modelo; ISO-8601 en el contrato v2. |
| Identificador de movimiento | `{providerCode}:{externalMovementId}` en el contrato v2, para que no choque entre proveedores. |
| Cuenta | La web solo ve `accountId` (UUID de consent-service) y `maskedRef`. El número de cuenta del proveedor nunca sale de los servicios. |
| Respuesta inválida | Se descarta entera (nunca se usa a medias). La cuenta queda como desconocida y el proveedor como no disponible. |

## 3. sim-a (contrato A)

**[SPEC]**
**Saldo:** `GET /accounts/{id}/balance`

| Campo de sim-a | Modelo común (`Balance`) | Contrato v2 (`AccountBalance`) | Nota |
| --- | --- | --- | --- |
| `accountId` | `externalAccountId` | — (se reemplaza por el UUID de consent) | Debe coincidir con la cuenta pedida |
| `currency` | `currency` | `currency` | ISO 4217 |
| `available` (texto, 4 decimales) | `amount` | `cents` | Saldo disponible |
| — | `type = AVAILABLE` | `balanceType = "AVAILABLE"` | sim-a solo informa saldo disponible |
| `updatedAt` (ISO-8601) | `updatedAt` | `updatedAt`, `stale` | `stale` si es anterior a `app.query.stale-after` |

**Movimientos:** `GET /accounts/{id}/movements?offset&limit&from&to`

| Campo de sim-a | Modelo común (`Movement`) | Contrato v2 (`Movement`) | Nota |
| --- | --- | --- | --- |
| `items[].movementId` | `externalMovementId` | `id` = `sim-a:{movementId}` | |
| `accountId` | `externalAccountId` | `accountId` (UUID de consent) | Debe coincidir con la cuenta pedida |
| `items[].amount` (texto, 4 decimales) | `amount` | `cents` con signo | |
| `items[].currency` | `currency` | `currency` | |
| `items[].direction` `DEBIT`/`CREDIT` | `direction` | `kind` `debit`/`credit` | Otro valor: respuesta mal formada |
| `items[].occurredAt` (ISO-8601) | `occurredAt` | `occurredAt` | |
| `items[].description` | `description` | `title` | Si viene vacío: «Débito» o «Crédito» |
| — | — | `status = "completed"` | sim-a no tiene estados de movimiento (ver §5) |

**Paginación:**
- se recorre por offset de a 50 hasta recibir una página incompleta, con un máximo de 40 páginas;
- una página más grande que lo pedido es una respuesta mal formada;
- `from` y `to` se pasan a sim-a, que filtra.

**Exclusiones justificadas:**

| Campo | Motivo |
| --- | --- |
| `page.offset`, `page.limit`, `page.total` | El fin se detecta por la página incompleta; `total` puede cambiar durante el recorrido. |
| `GET /accounts` (`holderRef`, `label`) | La lista de cuentas viene de consent-service (§6). `label` no se muestra: la web nombra la cuenta como «Cuenta en {moneda}». |

## 4. sim-b (contrato B)

**[SPEC]**
**Saldo:** `GET /v1/wallets/{acct}/balance`

| Campo de sim-b | Modelo común (`Balance`) | Contrato v2 (`AccountBalance`) | Nota |
| --- | --- | --- | --- |
| `acct` | `externalAccountId` | — (UUID de consent) | Debe coincidir con la cuenta pedida |
| `ccy` | `currency` | `currency` | ISO 4217; define los decimales de `ledger_minor` |
| `ledger_minor` (entero, unidad menor) | `amount` = `ledger_minor / 10^decimales` | `cents` | Saldo contable |
| `balance_type` | `type = LEDGER` | `balanceType = "LEDGER"` | Si viene otro valor, la respuesta es mal formada |
| `as_of` (epoch ms) | `updatedAt` | `updatedAt`, `stale` | Debe ser mayor que 0 |

**Movimientos:** `GET /v1/wallets/{acct}/movements?cursor&limit`

| Campo de sim-b | Modelo común (`Movement`) | Contrato v2 (`Movement`) | Nota |
| --- | --- | --- | --- |
| `results[].txn` | `externalMovementId` | `id` = `sim-b:{txn}` | |
| `acct` | `externalAccountId` | `accountId` (UUID de consent) | |
| `results[].amt_minor` | `amount` | `cents` con signo | |
| `results[].ccy` | `currency` | `currency` | |
| `results[].kind` `D`/`C` | `direction` | `kind` `debit`/`credit` | Otro valor: respuesta mal formada |
| `results[].posted_ms` (epoch ms) | `occurredAt` | `occurredAt` | |
| `results[].memo` | `description` | `title` | Si viene vacío: «Débito» o «Crédito» |
| — | — | `status = "completed"` | sim-b no tiene estados de movimiento |

**Paginación:**
- se sigue `next_cursor` hasta que llega nulo, con un máximo de 40 páginas;
- un cursor repetido es una respuesta mal formada;
- sim-b no filtra por fecha, así que el adaptador aplica `[from, to]` después de leer.

**Exclusiones justificadas:**

| Campo | Motivo |
| --- | --- |
| `GET /v1/wallets` (`owner`) | Igual que sim-a: la lista de cuentas viene de consent-service. |

## 5. Diferencias de RF-37 sin representar

**[SPEC]**
| Diferencia | Estado |
| --- | --- |
| Estados de movimiento | Ningún simulador los tiene. El contrato v2 informa siempre `completed` [?]. |
| Capacidades por proveedor | El catálogo existe (`provider_capability`), pero los adaptadores no lo usan todavía (RF-17, RF-20). |
| Condiciones de autorización (OAuth2, API Key, HMAC) | Declaradas en el catálogo; las llamadas a los simuladores no se autentican (RF-40, D-09). |

## 6. Cuentas y titulares

**[SPEC]**
- Las cuentas que se vinculan vienen de `ProviderCatalog` en consent-service, una copia de las semillas: sim-a `A-0001` ARS y `A-0002` USD; sim-b `B10001` USD y `B10002` EUR.
- `linked_account.masked_ref` es `****` seguido de los últimos 4 caracteres del número de cuenta.
- [?] Falta la correspondencia entre el usuario de Keycloak y el titular del simulador (`holderRef` en sim-a, `owner` en sim-b). Hoy todo usuario ve las mismas cuentas (RNF-02).
- Fechas de las semillas: son relativas al momento de carga o de `resetData` (`now() - 5 min`) y conservan las distancias originales entre el saldo y cada movimiento (`V3__relative_seed_dates.sql`, `sim-reset.sql`). Los resultados esperados se comparan en términos relativos («hace 3 días»), no con fechas absolutas.
- Que consent-service lea las cuentas del adaptador (`accounts()`) en lugar de la copia también queda pendiente. La copia rompe el aislamiento de RF-33.

## 7. Historial de cambios

**[NOTE]**
- 1.1.0 · Fechas relativas de las semillas.
- 1.0.0 · Mapeo de sim-a y sim-b después de los adaptadores reales de Integración 3. sim-c queda para OE7.
