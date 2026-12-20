# Evaluación de resiliencia (OE6)

**Version 0.3.0** · InterWallets · 2026-12-20

## AI READING INSTRUCTION
Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

**[SPEC]**
Para la nueva serie, usar el [protocolo experimental y sus criterios de aceptación](oe6-resilience-protocol.md) y la [ficha de ejecución](oe6-run-record.md). Los apartados siguientes describen el desarrollo y las observaciones históricas.

## 1. Configuración inicial del piloto (66b4e6f)

**[NOTE]**
- Perfiles `integration-service` (`apps/backend/integration-service/src/main/resources/`):
  - `application-baseline.yml`: solo comentario; hereda defaults de `application.yml` (retry `max-attempts: 1`, CB `minimum-number-of-calls: 1000`, `failure-rate-threshold: 100`, `sliding-window-size: 20`, `wait-duration-in-open-state: 30s`, `permitted-number-of-calls-in-half-open-state: 5`). Efecto: 1 intento y CB que puede abrir tras 20 fallos consecutivos.
  - `application-retry.yml`: `max-attempts: 3`, `wait-duration: 300ms`, backoff exponencial x2. CB heredado de la configuración inicial.
  - `application-cb.yml`: CB `minimum-number-of-calls: 10`, `failure-rate-threshold: 50%`, `wait-duration-in-open-state: 30s`, `permitted-number-of-calls-in-half-open-state: 3`. Retry queda en default (1 intento).
  - `application-full.yml`: retry (3, 300ms, x2) + CB (10, 50%, 30s, 3 en half-open).
- `ResilientProviderAdapter`: envuelve solo lecturas (`accounts/balances/movements/lookup`) con `Retry` por fuera y `CircuitBreaker` por dentro; `execute/debit/credit` delegan directo (sin retry, sin CB). Ante `CallNotPermittedException` lanza `ProviderUnavailableException(code=circuit_open)`. Instancias por proveedor (`sim-a/sim-b/sim-c`) desde `ProviderAdapterConfiguration`.
- Timeouts reales: `app.providers.*.connect-timeout=PT1S`, `read-timeout=PT2S` (`ProviderProperties`, aplicados en `ProviderAdapterConfiguration` con `JdkClientHttpRequestFactory`). Presupuesto total de consulta: `app.query.budget=PT3.5S` (`QueryProperties`, aplicado por `RemoteQueryReader` con deadline + `Future.get(remaining)`).
- Gateway: `CircuitBreaker` Resilience4j (`sliding-window-size 20`, `minimum 10`, `failure-rate 50%`, `wait 10s`, `permitted half-open 5`) + `TimeLimiter 5s`; fallback `FallbackController` responde 503 `service_unavailable` sin detalles. Rate limit Redis `replenishRate=20/s`, `burstCapacity=40`, key por JWT subject (`userKeyResolver`).
- Simuladores A/B: `/sim-admin` (management 9101/9102, base path `/`) con `latencyMs,failureRate,down,staleData,resetData`; `SimControlFilter` aplica down/latencia/fallo inyectado a requests (cuenta requests). `staleData` fija fechas antiguas (A: 2025-01-01T00:00:00Z; B: epoch 1735689600000). `resetData` recarga `db/sim-reset.sql` (datos relativos a `now()`).
- Marcado parcial: `RemoteQueryReader` marca proveedor `UNAVAILABLE` si la lectura falla/expira y deja montos `null` (nunca 0); `BalanceTotals` marca `complete=false` cuando falta un monto. `movements` acumula `unavailableProviders`. `stale` se marca cuando `updatedAt < now - staleAfter` (24h). No existe campo de "respuesta incompleta/malformada" en la API de query; la respuesta malformada del proveedor se normaliza a `ProviderUnavailableException` (503 en integration) y termina como proveedor no disponible/parcial.
- Tests existentes: `ResilientProviderAdapterTests` (no había antes; se agregó), `ProviderAdapterConfigurationTests`, `InternalIntegrationControllerTests` (mapea 503/502/404), `RemoteQueryReaderTests` (parcial, stale, timeout presupuesto, no afectado), `GatewayRateLimitTests`.

## 2. Condición de equidad (baseline)

**[SPEC]**
La [alarma del piloto](../results/oe6/2026-12-18/cb-baseline-alarma.md) mostró que el mínimo efectivo estaba limitado por la ventana de 20 llamadas. El cambio `48ad600` fija ambos valores en 1.000 para `baseline` y `retry`. Comprobar que sus circuitos se mantienen cerrados durante cada celda.

## 3. Cambios implementados (mínimos)

**[SPEC]**
- Simuladores A/B: agregado modo `incomplete` en `SimControlState`, expuesto en `/sim-admin` (`incomplete` y contador `requestCounts` por endpoint + `__total__`, se reinicia con `resetData`). `SimControlFilter` registra cada request. Con `incomplete=true` se omite un campo obligatorio (A: `available`/`amount`; B: `ledger_minor`/`amt_minor`) para probar RF-39/RNF-13.
- Tests agregados: `integration-service` `ResilientProviderAdapterTests` (retry solo lecturas, no retry en `execute`, máximo 3 intentos, CB abre/rechaza sin llamar/probe half-open). Los tests existentes de `RemoteQueryReader` ya cubren parcial sin cero, proveedor no afectado y stale.
- Harness: `scripts/resilience/run_resilience.py` (Python stdlib), `scripts/resilience/summarize.py`, `scripts/resilience/README.md`, `scripts/resilience/compose.resilience.yml` (composición autónoma para perfil de integration-service y rate limit configurable).
- No se modificó sim-c ni su adaptador. No se borró código; se mantuvieron comentarios B-12/Bulkhead/TimeLimiter.

**[SPEC]** Para RNF-13 se conserva el detalle de cada cuenta antigua y se excluye su importe de los totales vigentes. Ver el [contrato y la evidencia histórica](../results/oe6/2026-12-18/rnf13-evidencia.md).

## 4. Hallazgo de RF-39 (respuesta incompleta)

**[NOTE]**
- Con `incomplete=true` el simulador omite un campo obligatorio. `ProviderReads`/adaptadores detectan el payload malformado y lanzan `MalformedProviderResponse` (mapped a 502 en integration-service); `query-service` lo trata como lectura fallida y marca el proveedor `UNAVAILABLE` con monto `null` (parcial), sin presentar el valor como completo ni como cero. Esto cumple la parte de "no presentar como completa/parcial engañosa" (RNF-13), pero la señal es "proveedor no disponible", no un estado específico "respuesta incompleta" en la API. Se documenta como hallazgo; no se introdujo un cambio de contrato mayor.

## 5. Evidencia y alcance

**[NOTE]** La [serie final](../results/oe6/2026-12-18/summary.md) contiene 9 de 92 celdas. Incluye una repetición de los ocho escenarios de referencia y una del escenario normal con reintentos. La [bitácora](../results/oe6/2026-12-18/environment.md) distingue las versiones declaradas y los límites de reproducibilidad.

**[SPEC]** Seguir la [guía de ejecución](../../scripts/resilience/README.md) para una nueva serie. La matriz cubre saldos por API con un cliente secuencial. No acredita carga concurrente ni comportamiento de la web o las transferencias.

## 6. Historial

**[NOTE]**
- 0.3.0 · Vinculación con el protocolo de la serie corregida y su ficha.
- 0.2.0 · Corrección del mínimo efectivo y trazabilidad de la ejecución interrumpida.
- 0.1.0 · Borrador inicial de verificación y cambios mínimos.
