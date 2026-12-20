# Entorno de ejecución OE6

- Fecha: 2026-12-18.

## Procedencia de los resultados

**[NOTE]** La bitácora inicial menciona la base `66b4e6f` y la versión de trabajo `f948d3a` con cambios sin confirmar. El campo `commit_sha` lo declara el ejecutor y por sí solo no identifica el contenido de las imágenes.

| Serie | SHA registrado en los CSV | Filas, incluidos los sondeos |
| --- | --- | ---: |
| Humo del piloto | `2cc0504` | 10 |
| Piloto | `f948d3a` | 160 |
| Piloto | `873e450` | 301 |
| Verificación rápida | `873e450` | 301 |
| Final interrumpida | `873e450` | 251 |

**[BUG]** El [resumen del piloto](summary-piloto.md) y sus alarmas contabilizan 320 filas. La carpeta conserva 461 sin contar el humo. No se puede reconstruir ese resumen tratando la carpeta como una sola ejecución.

**[?]** La rama publicada parte de `8d9097f` y el commit `d93c672` incorpora los archivos. No se ha demostrado la equivalencia de las imágenes medidas con esa versión. La [verificación](summary-verificacion.md) y la [serie final](summary.md) deben interpretarse por separado. Para comparar perfiles hace falta una nueva serie completa con una versión identificada.

## Equipo de ejecución

- SO: Windows 32NT (host de desarrollo).
- Docker: 29.4.3 / Docker Desktop 4.73.1; daemon disponible; 8 CPU; memoria visible 12.469 GB; límite por contenedor 11.61 GiB.
- Python: 3.14.0 (stdlib).
- Java/Gradle: Gradle wrapper del repo (`./gradlew.bat`).

## Stack levantado

Compose autónomo `scripts/resilience/compose.resilience.yml`: postgres, keycloak, redis, eureka-server, api-gateway, consent-service, query-service, integration-service, sim-a, sim-b. Excluidos: kafka, transfer-service, audit-service, web, sim-c, caddy. Todos los contenedores `healthy` antes del piloto.

## Condiciones de evaluación (difieren de producción)

| Condición | Evaluación | Producción | Motivo / impacto |
|---|---|---|---|
| Rate limit del gateway | `GATEWAY_RATE_REPLENISH=50`, `GATEWAY_RATE_BURST=100` | 20/40 | Evita 429 espurios con ≤10 req/s; cualquier 429 observado se reporta aparte e invalida la celda |
| Actuator de integration-service | `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,circuitbreakers,circuitbreakerevents` y evento habilitado | `health,info` | Solo en el compose de evaluación; permite capturar estados y transiciones del CB con el token de evaluación |
| Host del harness | `127.0.0.1` | `localhost` | Evita el fallback IPv6 `::1` (~2 s por petición); ver `diagnostico-latencia-e1.md` |
| Cliente Keycloak | `interwallets-eval`, confidencial, `directAccessGrantsEnabled=true`, `fullScopeAllowed=true`, mapper de audiencia `interwallets-api` y mapper de roles de realm | Cliente web sin ROPC | Necesario para token de prueba por password grant; creado por Admin API, sin tocar `realm-interwallets.json` |
| Perfil de resiliencia | Variable `SPRING_PROFILES_ACTIVE` de integration-service fijada por celda (`baseline`/`retry`/`cb`/`full`) | Perfil único declarado | Permite comparar mecanismos; no cambia código de negocio |
| Simuladores | sim-a no afectado; sim-b con falla inyectada por `/sim-admin`; `resetData` por celda | Proveedores simulados | Reinicio por celda y fallos transitorios probabilísticos |
| Carga | Una sola consulta secuencial por observación, intervalo 0,15 s | Concurrencia real | No es prueba de carga (RNF-21 fuera de alcance) |
| Kafka | Sin broker; `KAFKA_FUNCTIONS=""` en consent-service | Streams activos | El flujo de consulta no depende de Kafka |

## Verificación previa al humo

- Cliente de evaluación creado vía Admin API de Keycloak (no se modificó el JSON importado). Token con `aud=interwallets-api`, `azp=interwallets-eval`, `scope=openid profile accounts:read email`, `realm_access.roles=[wallet-viewer, wallet-user]`, `expires_in=300` s.
- Vínculos READ creados por API (`POST /api/consent/providers/sim-a/link` y `.../sim-b/link`), ambos `status=linked`, sin modificar la BD directamente.
- Consulta manual por gateway: `GET http://localhost:8080/api/queries/balances` → **HTTP 200**. Respuesta guardada en `manual-balance-response.json`.
- Contraste con semilla: sim-a `ARS/AVAILABLE=125075`, `USD/AVAILABLE=48000`; sim-b `USD/LEDGER=987654`, `EUR/LEDGER=125000`; coincidencia exacta (`match=True`), `providers_status=[('sim-a','ok'),('sim-b','ok')]`,Totals `complete=true`.
- Humo `E1-normal/baseline`, 10 observaciones: 10/10 `completa`, CSV `raw/piloto/E1-normal__baseline__r1-smoke.csv`.
- `docker stats --no-stream` capturado antes del piloto en `docker-stats-pre-piloto.txt` y antes del piloto repetido en `docker-stats-pre-piloto-2.txt`.
- Diagnóstico de latencia: `localhost` resuelve `::1` primero y el cliente Python esperaba ~2 s antes de usar IPv4; ver `diagnostico-latencia-e1.md`. El piloto repetido usa `127.0.0.1` en el harness.
- Los dos primeros intentos del piloto repetido se descartaron: el health de Actuator respondía antes del registro en Eureka y, además, Spring Cloud LoadBalancer mantenía instancias en caché tras cada reinicio (query-service devolvía 500 `No instances available for integration-service`, o la respuesta marcaba ambos proveedores `unavailable`). `run_matrix.py` ahora espera `UP` en Eureka y ejecuta una sonda funcional por gateway que exige `sim-a=ok` y `sim-b=ok` antes de descartar el calentamiento y medir.
- RNF-13: `staleData=true` produce `as_of=2025-01-01` (>24 h respecto de `staleAfter=PT24H`); ver `e7-sim-b-stale-raw.json`, `e7-sample-response.json` y `rnf13-evidencia.md`. El test de reproducción falla a propósito y no se corrigió el código de producción.

## Perfiles del piloto inicial

- baseline: retry max-attempts=1, wait 500 ms (sin reintento efectivo); CB minimumNumberOfCalls=1000 (Resilience4j lo limita a slidingWindowSize=20), failureRateThreshold=100, waitDurationInOpenState=30 s, permittedNumberOfCallsInHalfOpenState=5. Abre tras 20 fallos al 100 %; ver `cb-baseline-alarma.md`.
- retry: max-attempts=3, wait 300 ms, exponentialBackoff x2; CB como baseline (abre en los mismos escenarios).
- cb: retry 1 intento; CB minimumNumberOfCalls=10, failureRateThreshold=50, slidingWindowSize=20, waitDurationInOpenState=30 s, permittedNumberOfCallsInHalfOpenState=3.
- full: retry 3/300 ms/x2 + CB 10/50 %/20/30 s/3.

**[NOTE]** Tras la alarma del piloto, el cambio `48ad600` igualó la ventana y el mínimo a 1.000 en `baseline` y `retry`.

## Timeouts reales

- integration-service → proveedor: connect 1 s, read 2 s (`ProviderProperties`).
- query-service: presupuesto total 3,5 s (`QueryProperties`/`RemoteQueryReader`).
- gateway: TimeLimiter 5 s; CB 10/50 %/20, espera 10 s, 5 en half-open.

## Reglas de corrida aplicadas

- 429 no cuenta como falla del proveedor; se reporta en columna propia y la celda queda inválida.
- 401 es error de harness: se renueva token y se reintenta una vez; se reporta en columna propia.
- Señales de alarma en piloto: E1 con respuestas no `completa`; CB abierto en `baseline`; 401 o 429; más de un intento por endpoint de saldo de B y observación en `baseline`; cualquier `incorrecta`. Ante cualquiera, detener y reportar.
- Durante la corrida final, `docker stats --no-stream` antes y durante la ejecución; detener si un contenedor se reinicia por memoria o el uso total supera 85 %.
- Resultado de la verificación rápida: `STOP=false`; `baseline` y `retry` conservaron el CB `CLOSED` en la verificación rápida E3/E5/E6 y E6 recuperó en los cuatro perfiles. La corrida final alcanzó el corte duro de 17:30 UTC con 9/92 celdas completas; ver `summary.md` y `alarms-final.json`.
