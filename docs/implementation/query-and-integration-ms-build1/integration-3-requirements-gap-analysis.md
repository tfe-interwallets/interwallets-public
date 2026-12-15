# Integración 3: lo construido frente a los requisitos 01–09
**Version 1.7.0** · InterWallets · 2026-12-13

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como el estado verificado de cada requisito después de Integración 3 (opción C). Leé `[BUG]` como malas prácticas detectadas en el código (§8). Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de decidir o de verificar. Fuente de los requisitos: [especificación 01–09](../../specification/README.md). Lo construido está en el [plan completo](integration-3-full-plan.md).

---

## 1. Alcance y evidencia

**[NOTE]**
- **Alcance:** Billeteras, Saldos y Movimientos de punta a punta (web → BFF → api-gateway → consent-service, query-service, integration-service → sim-a, sim-b). Transferencias, eventos y auditoría quedaron fuera de este build.
- **Evidencia:**
  - lectura del código y tests (web 25, consent-service 35, integration-service 21, query-service 37, sim-a 3, sim-b 3);
  - prueba de punta a punta con los simuladores, hecha por el equipo después del build.
- **Línea base:** la columna «Estado declarado» de [04-use-cases-traceability §3](../../specification/04-use-cases-traceability.md#3-matriz-requisito--caso-de-uso-componente-amenaza-y-estado-declarado). Para RF-09 a RF-13, RF-16, RF-18 y RF-33, esa columna quedó desactualizada.

## 2. Requisitos cumplidos

**[SPEC]**
| Req. | Evidencia |
| --- | --- |
| RF-04, RF-05, RF-06, RF-48 | Billeteras usa consent-service real: vincular, revocar y renovar. query-service pide las cuentas con consentimiento READ vigente en cada consulta, así que un consentimiento vencido o revocado bloquea la lectura (T-18). |
| RF-07 | Billeteras distingue vinculado, vencido, revocado y «Sin respuesta». |
| RF-09, RNF-11 | Cada importe lleva proveedor, moneda, tipo de saldo y fecha de actualización. |
| RF-10 | Los totales suman solo la misma moneda y el mismo tipo de saldo. El USD contable de sim-b no se suma al USD disponible de sim-a. |
| RF-12 | Vista única de movimientos de varios proveedores, cada uno identificado. El orden es provisional (D-02). |
| RF-18 | Si un proveedor no responde, la consulta queda parcial: se nombra al proveedor, su importe aparece como «Desconocido» (nunca 0) y el total se marca como parcial. |
| RF-33 | Los contratos de sim-a y sim-b solo se conocen dentro de su adaptador; fuera de integration-service todo usa el modelo común. Excepción: consent-service guarda un catálogo de cuentas copiado de las semillas (ver §4). |
| RNF-40, T-11 | Las respuestas de los proveedores se validan: campos obligatorios, moneda ISO, importe parseable y no negativo, tamaño de página, cursor repetido. Una respuesta inválida devuelve 502, se descarta entera y la consulta queda parcial. |
| RNF-14, RNF-15 | Las cuentas se leen en paralelo con un plazo total de 3,5 s. Un proveedor lento no bloquea a los demás. |
| RNF-16 | Ninguna llamada queda sin límite de espera: integration-service usa 1 s de conexión y 2 s de lectura; query-service, un plazo de 3,5 s. |
| RNF-17, RNF-18, DEC-12 | Retry y circuit breaker por proveedor, solo en lecturas. Un test verifica que las instancias se registran desde `resilience4j.*`. |
| RNF-41 | La web ve el UUID de `linked_account` y la referencia enmascarada, nunca el número de cuenta del proveedor. |
| RF-45, RNF-43 | Los endpoints `/internal/**` no tienen ruta en el gateway. |
| RF-36, RNF-25 (diseño) | En el front, agregar un proveedor es una línea de color, con fallback neutro. query-service no cambia. sim-c quedó comentado con `[OE7-EXTENSION]`. |

## 3. Requisitos cumplidos en parte

**[SPEC]**
| Req. | Brecha |
| --- | --- |
| RF-13 | sim-a pagina por offset con orden por fecha descendente. Si entra un movimiento durante el recorrido, el desplazamiento puede duplicar u omitir un elemento. |
| RF-16 | Umbral de 24 h, provisional (D-03). Desde el 2026-12-12 las semillas tienen fechas relativas al reinicio: fresco tras `resetData`, antiguo con `staleData`. Falta fijar el umbral definitivo. |
| RNF-13 y regla de 3.3.5 | El total figura como completo aunque sume datos antiguos o de momentos distintos. La antigüedad solo se indica por cuenta. |
| RF-11 | El estado del movimiento es siempre `completed`. Los simuladores no tienen estados de movimiento, aunque RF-37 los incluye entre las diferencias. |
| RF-09 | El contrato v2 usa centavos (`long`) y sim-a informa 4 decimales; se redondea con HALF_EVEN. Con las semillas actuales no hay pérdida (RNF-34). |
| RF-19 | Hay reintento manual y se actualiza la hora de consulta. El mecanismo y la frecuencia siguen abiertos (D-04). |
| RF-46 | query-service reenvía el `X-Correlation-Id`. integration-service no lo propaga a los simuladores ni lo agrega a los logs. |
| Escenario «consentimiento vencido» (02 §6) | Solo Billeteras pide renovar. En Saldos y Movimientos el proveedor vencido desaparece sin aviso. |
| RNF-29 | ~~Los clientes HTTP de query-service no tienen tests~~. Corregido el 2026-12-13 (§8.5): `ConsentServiceClientTests` e `IntegrationServiceClientTests` cubren la lectura del JSON con Jackson 3, los códigos de error y el reenvío de cabeceras. La resolución por Eureka sigue sin test. |

## 4. Requisitos no cumplidos

**[SPEC]**
| Req. | Situación |
| --- | --- |
| RF-03, RNF-02, T-03 | No existe la correspondencia entre el usuario de Keycloak y el titular del simulador: cualquier usuario que vincule sim-a ve las cuentas de `customer-1`. Además, el endpoint interno de integration-service lee cualquier cuenta con `SCOPE_accounts:read`, así que la autorización por objeto depende del gateway y de que solo query-service lo llame. |
| RF-33 (excepción) | `ProviderCatalog` de consent-service copia las cuentas de las semillas de los simuladores. Cambiar una semilla obliga a cambiar consent-service. |
| RF-17 | Todo fallo se informa como «no disponible». No se consulta el catálogo de capacidades. |
| RF-20 | Las capacidades no se exponen. |
| RNF-21 | Falta la dependencia `resilience4j-bulkhead`, así que no hay bulkhead ni límite de concurrencia en las lecturas paralelas de query-service. |
| RF-47 | No hay métricas de evaluación (intentos, proporción completas/parciales, recuperación). |
| RF-35 | Se cubre con el [mapeo proveedor → modelo común](../provider-contract-mapping.md) (2026-12-12). |
| RF-39 | Los simuladores todavía no simulan respuestas incompletas. La validación RNF-40 solo se probó con mocks. |
| RNF-36 | No hay verificación reforzada al vincular (D-14). |

## 5. Diferencias con la documentación

**[SPEC]**
Se trasladan al informe desde [report-updates](../../specification/report-updates.md) (U-04, U-13 a U-22) y [09-open-issues](../../specification/09-open-issues.md) (D-02, D-03, D-16).

| Documento | Dice | Código |
| --- | --- | --- |
| 05 §2 | `/api/consents/**`, `/api/accounts/**` | `/api/consent/providers/...` |
| 05 §1 y §3, 04 §3 | Adaptadores y clientes de query-service son stubs; las consultas son «Demo» | Adaptadores sim-a y sim-b reales; clientes reales |
| 05 §8, D-16 | 5 s por llamada; bulkhead de 20 | 1 s de conexión y 2 s de lectura en integration-service; 3,5 s de plazo en query-service; sin bulkhead |
| 09 D-02, D-03 | Abiertas | Valores provisionales en el código |
| RNF-26 | Los cambios de contrato se documentan | El contrato v2 solo estaba en `docs/implementation/` (ver U-13) |
| DEC-13 | La web demo usa MSW para los escenarios | Billeteras, Saldos y Movimientos ya no usan MSW; los escenarios se arman con `/sim-admin` |

## 6. Riesgos para la evaluación

**[SPEC]**
1. **OE6:** con los perfiles `retry` y `full`, una lectura puede tardar unos 7 s (3 intentos de 2 s más backoff), pero query-service corta a los 3,5 s. La comparación mediría el plazo, no el mecanismo. Hay que alinearlos antes de la corrida piloto (D-16).
2. **OE8, RF-43:** Billeteras, Saldos y Movimientos muestran «Simulador A/B» con varias monedas, mientras Transferencias sigue con Sauce, Junco y Ceibo en ARS.
3. **RF-16:** ~~«Dato antiguo» siempre activo con las semillas actuales~~. Corregido el 2026-12-12 (§7.3).
4. **RF-12:** ~~query-service ordenaba el instante como texto~~. Corregido el 2026-12-12 (`MovementOrder`, §7.2), junto con el filtro y la agrupación por día en la web, que ahora usan el día de Buenos Aires.
5. **RNF-41, RNF-42:** ~~los mensajes de `MalformedProviderResponse` incluyen el número de cuenta del proveedor~~. Corregido el 2026-12-13 (§8.5): mensajes, cuerpo `ProviderError` y logs ya no llevan el número de cuenta. Queda la ruta interna `/internal/integration/**`, que aún lo lleva en la URL (OE4).
6. **OE7, B-22:** falta etiquetar la versión de referencia antes de integrar sim-c.

## 7. Cierre del incremento 1

**[NOTE]**
Integra el antiguo plan de cierre (`integration-3-increment-1-closure-plan.md`, v1.4.0). Base: incremento 1 de [05-architecture-design §9](../../specification/05-architecture-design.md#9-construcción-incremental) («contrastar saldos y movimientos con los datos de referencia»).

### 7.1 Estado

**[SPEC]**
| # | Paso | Estado |
| --- | --- | --- |
| 1 | Prueba de punta a punta con sim-a y sim-b | Hecho (equipo, 2026-12-12) |
| 2 | Documentar RF-35 y el contrato v2; registrar D-02, D-03 y D-16 | Hecho (2026-12-12): [mapeo](../provider-contract-mapping.md), [report-updates](../../specification/report-updates.md) U-04 y U-13 a U-22, [09-open-issues](../../specification/09-open-issues.md) |
| 3 | Orden de movimientos por instante (RF-12) y día en Buenos Aires | Hecho (2026-12-12): §7.2 |
| 4 | «Dato antiguo» útil con las semillas (RF-16) | Hecho (2026-12-12): opción A, §7.3 |

### 7.2 Orden de movimientos (RF-12, D-02)

**[SPEC]**
**Problema:** query-service ordenaba `occurredAt` como texto. `Instant.toString()` omite los decimales cuando valen cero, así que en el mismo segundo «…:00Z» queda después de «…:00.500Z», aunque sea anterior. sim-b informa milisegundos, así que el caso puede darse.

**Cambios (hechos el 2026-12-12):**
1. `RemoteQueryReader` y `MockQueryFixtures`: ordenar con el `Instant` (fecha descendente) y desempatar por cuenta y después por id. Es el mismo criterio que ya usa la web, así backend y front coinciden. La salida sigue siendo ISO-8601.
2. Web, `filterMovements` (`lib/movements/movement-filters.ts`):
   - el orden ya usa `Date.parse`, no cambia;
   - **se corrigió el filtro por día**: usaba la fecha UTC (`occurredAt.slice(0, 10)`), así que un movimiento de las 22:00 en Buenos Aires caía en el día siguiente. Ahora usa el día en `America/Argentina/Buenos_Aires`, igual que `formatInstant`.
3. Desempate registrado en D-02 y en U-17.

**Tests:**
- query-service: dos movimientos en el mismo segundo, uno con milisegundos y otro sin, salen en orden cronológico inverso; a igual instante desempata la cuenta.
- web: un movimiento a las 01:00Z aparece en el día anterior del filtro.

### 7.3 «Dato antiguo» con las semillas (RF-16, D-03)

**[SPEC]**
**Problema:**
- Las semillas fechan los saldos el 2026-02-01 (sim-a) y el 2026-01-01 (sim-b `as_of`). Con el umbral de 24 h, todo dato sale siempre como antiguo.
- La marca no distingue nada, así que la tarea del guion «identificar información antigua» (RNF-23) pierde sentido.
- `staleData=true` en `/sim-admin` ya fuerza un instante de 2025-01-01: es el modo controlado de producir un dato antiguo.

**Opciones:**

| Opción | Cambio | A favor | En contra |
| --- | --- | --- | --- |
| **A. Semillas relativas al reinicio** (recomendada) | En cada simulador, `V3__relative_seed_dates.sql` y `sim-reset.sql` calculan las fechas desde `now()`: saldos 5 minutos antes, movimientos con los mismos desfasajes relativos que hoy. sim-b, en epoch ms. Umbral: sigue en 24 h | Fresco tras `resetData`; antiguo solo con `staleData` o después de 24 h sin reinicio. Los resultados esperados siguen fijos en lo relativo (RF-38) | Toca los 2 simuladores (y sim-c para OE7). Los tests y guiones comparan fechas relativas, no absolutas. Hay que reiniciar antes de cada sesión |
| B. Subir el umbral | `QUERY_STALE_AFTER` a, por ejemplo, P365D | Sin código | Vacía de sentido RF-16; las semillas vuelven a quedar antiguas en febrero de 2027 |
| C. Mover las fechas fijas | Nuevas fechas absolutas recientes | Simple | El mismo problema vuelve a las 24 h; no es reproducible en el tiempo |

**Decisión (2026-12-12):** opción A. El umbral sigue en 24 h, provisional (D-03).

**Implementado:**
- `V3__relative_seed_dates.sql` y `sim-reset.sql` en sim-a y sim-b.
- Referencia R = `now() - 5 min`: los saldos quedan en R.
- Cada movimiento conserva su distancia original al saldo:
  - sim-a: entre 1 día y 17 días antes, así que dos movimientos caen en «Últimos 7 días» y todos en «Últimos 30 días»;
  - sim-b: entre 21 h y 2,6 días antes.
- Los movimientos se calculan desde el saldo ya insertado, porque el reinicio ejecuta una sentencia por transacción y `now()` variaría entre ellas.
- Tests de cada simulador, después de la migración y después del reinicio.
- sim-c queda igual hasta OE7.
- Documentado en [local-development](../../local-development.md) (`resetData` antes de una demo o sesión), en el [mapeo](../provider-contract-mapping.md) y en D-03. sim-c recibe el mismo cambio en OE7, registrado en el diff de la extensión.

### 7.4 Verificación

**[SPEC]**
**Tests automatizados** (en verde el 2026-12-12):
- `./gradlew :backend:query-service:test :backend:simulators:sim-a:test :backend:simulators:sim-b:test` (query 20, sim-a 3, sim-b 3);
- `pnpm test:web` (25), `pnpm lint`, `pnpm typecheck`.

**De punta a punta (a repetir):** §7.2 y §7.3 cambiaron `web`, `query-service`, `sim-a` y `sim-b` después de la prueba del equipo. Compose levanta imágenes compiladas, así que hay que reconstruir esas cuatro. consent-service e integration-service no cambiaron.

```text
docker compose --profile sims up --build --wait web query-service sim-a sim-b
# o reconstruir todo (más lento, mismo resultado): docker compose --profile sims up --build --wait
curl -X POST "http://localhost:9101/sim-admin?resetData=true" -H "Content-Type: application/json"
curl -X POST "http://localhost:9102/sim-admin?resetData=true" -H "Content-Type: application/json"
```

La migración V3 se aplica sola al arrancar y ya deja los datos frescos; `resetData` solo hace falta para volver a fechar los datos o restaurar saldos y movimientos.

**Problemas encontrados al reconstruir (2026-12-12):**
- La base local de sim-a y sim-b venía de la rama `integration/balances`, con otra V3 (commit 48e5806). Flyway frenó el arranque por checksum distinta. Se borró esa fila del historial y se reiniciaron los datos ([local-development](../../local-development.md)). [?] Si esa rama se integra a `main`, hay que renumerar una de las dos V3.
- `/sim-admin` no aceptaba un `POST` con un solo parámetro: Actuator en Spring Boot 4 trata cada parámetro como obligatorio. Corregido con `@Nullable` en los tres simuladores, con un test HTTP en sim-a y sim-b. Además, el `POST` necesita `Content-Type: application/json`.

| Chequeo | Resultado esperado |
| --- | --- |
| Saldos, con sim-a y sim-b vinculados | Ninguna cuenta con «Dato antiguo»; actualizadas hace unos 5 minutos |
| `POST :9102/sim-admin?staleData=true` y refrescar Saldos | Solo las cuentas de sim-b muestran «Dato antiguo»; con `staleData=false`, vuelven a frescas |
| Movimientos, filtro «Últimos 7 días» | sim-a `A-MOV-0003` y `A-MOV-0005`, y los 3 de sim-b |
| Movimientos, filtro «Últimos 30 días» | Los 8 movimientos |
| Movimientos, orden | Del más reciente al más antiguo; el día de cada grupo en la lista móvil coincide con la hora local |

Sin reconstruir, los contenedores siguen con la versión anterior: semillas fijas (todo «Dato antiguo») y filtros de fecha vacíos.

**Despliegue en el servidor:** las imágenes nuevas llegan con el workflow `Deploy` (push a `main`). Después hay que ejecutar `resetData` desde los contenedores ([deployment §9](../../deployment.md#9-operación)).

**Etiquetas:** versión del incremento 1 y versión de referencia para OE7 (B-22), **cuando el equipo lo pida**.

## 8. Revisión de buenas prácticas (API y Java)

**[NOTE]**
Revisión del backend de Integración 3 (2026-12-12) con las skills del proyecto `java-springboot`, `api-design-principles` y `error-handling-patterns`. Cubre integration-service, query-service y los cambios en consent-service; el front queda fuera. No se cambió código. BP = buena práctica.

### 8.1 Importantes

**[BUG]**
| # | Problema | Dónde | Efecto | Arreglo propuesto |
| --- | --- | --- | --- | --- |
| BP-01 | El plazo de 3,5 s no cubre la llamada a consent-service: primero se piden las cuentas (1 s de conexión + 3,5 s de lectura) y después recién arranca el plazo de las lecturas en paralelo | [RemoteQueryReader.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/application/RemoteQueryReader.java), [QueryReaderConfiguration.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/infrastructure/client/QueryReaderConfiguration.java) | La consulta puede tardar ~8 s; el circuit breaker del gateway corta a los 5 s y el usuario recibe 504 en lugar de una consulta parcial | Calcular el límite al entrar y descontar de él la llamada a consent |
| BP-02 | `ConsentServiceClient` convierte cualquier `RestClientException` en 503, incluidos 401 y 403 | [ConsentServiceClient.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/infrastructure/client/ConsentServiceClient.java) | Con un token vencido o sin permiso, la web muestra «servicio no disponible» en lugar de pedir iniciar sesión | Propagar 401/403; 503 solo para 5xx y timeouts |
| BP-03 | `catch (ExecutionException)` de la lectura en paralelo trata cualquier fallo como proveedor caído | [RemoteQueryReader.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/application/RemoteQueryReader.java) `await` | Un error de deserialización (Jackson 3) o un `NullPointerException` se ve como «sim-a no respondió» para siempre. Los clientes no tienen tests (RNF-29) | Solo errores HTTP y timeouts dan «no disponible»; el resto se registra como error |

### 8.2 Medias

**[BUG]**
| # | Problema | Dónde | Arreglo propuesto |
| --- | --- | --- | --- |
| BP-04 | Tres formatos de error: consent usa `ProblemDetail` (RFC 9457) con `@RestControllerAdvice`; integration, un `ProviderError` propio con `@ExceptionHandler` en el controller; query, `ResponseStatusException` y `@ResponseStatus` (JSON por defecto de Spring) | [InternalIntegrationController.java](../../../apps/backend/integration-service/src/main/java/com/interwallets/integration/api/internal/InternalIntegrationController.java), [QueryController.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/api/QueryController.java), [DownstreamUnavailableException.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/application/DownstreamUnavailableException.java) | `ProblemDetail` en los tres, con un código estable como propiedad (`code`) |
| BP-05 | `/api/queries/movements` sin paginación ni rango de fechas: devuelve todo, hasta 2000 movimientos por cuenta, y la web filtra 7 o 30 días en el navegador. integration-service ya acepta `from` y `to` | [QueryController.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/api/QueryController.java) | Parámetros `from`/`to` (y un tope) en query-service, pasados a integration-service |
| BP-06 | Adaptadores HTTP en el paquete de dominio: `SimAProviderAdapter`, `SimBProviderAdapter` y `ProviderReads` usan `RestClient`, Jackson y códigos HTTP | [domain/port/](../../../apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/) | Dejar el puerto (`ProviderAdapter`) y las excepciones en `domain/port`; mover las implementaciones a `infrastructure/adapter` |
| BP-07 | Todo 4xx distinto de 404 se clasifica como 502 «respuesta mal formada», sin reintento | [ProviderReads.java](../../../apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/ProviderReads.java) `call` | 429 y 408 → 503 con reintento; 401/403 → error propio de credenciales |

### 8.3 Menores

**[BUG]**
| # | Problema | Dónde |
| --- | --- | --- |
| BP-08 | Contrato con tipos `String`: `status`, `kind`, `balanceType` y las fechas viajan como texto en lugar de enums e `Instant`. `MovementOrder` vuelve a parsear la fecha en cada comparación | [QueryResponses.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/api/QueryResponses.java), [MovementOrder.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/application/MovementOrder.java) |
| BP-09 | `POST /api/consent/providers/{id}/link` responde 201 sin encabezado `Location` | [ConsentProviderController.java](../../../apps/backend/consent-service/src/main/java/com/interwallets/consent/api/provider/ConsentProviderController.java) |
| BP-10 | `/api/queries/accounts/{id}/balance` y `/movements` leen todas las cuentas del usuario para devolver una; ninguna pantalla los usa | [QueryController.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/api/QueryController.java) |
| BP-11 | Si falta el registro de Resilience4j, se usan valores por defecto sin avisar (`getIfAvailable(RetryRegistry::ofDefaults)`). Debería frenar el arranque. Lo atenúa el test que verifica el registro | [ProviderAdapterConfiguration.java](../../../apps/backend/integration-service/src/main/java/com/interwallets/integration/infrastructure/adapter/ProviderAdapterConfiguration.java) |
| BP-12 | `resilience4j.timelimiter` y `resilience4j.bulkhead` configurados pero sin efecto (el adaptador no usa el time limiter; el bulkhead no tiene dependencia): sugieren una protección que no existe | `integration-service/src/main/resources/application.yml` |
| BP-13 | Detalles: `X-Correlation-Id` definido dos veces (`QueryController` y `DownstreamHeaders`); `Clock` creado dentro de `InternalIntegrationController` en lugar de inyectarse; TODO para mover la ruta base de `InternalConsentController` a la clase | [QueryController.java](../../../apps/backend/query-service/src/main/java/com/interwallets/query/api/QueryController.java), [InternalIntegrationController.java](../../../apps/backend/integration-service/src/main/java/com/interwallets/integration/api/internal/InternalIntegrationController.java), [InternalConsentController.java](../../../apps/backend/consent-service/src/main/java/com/interwallets/consent/api/internal/InternalConsentController.java) |

### 8.4 Ya registrados en otras secciones

**[NOTE]**
La revisión también encontró, ya anotados:
- autorización solo por scope en el endpoint interno de integration-service, sin control por objeto (§4, T-03);
- números de cuenta del proveedor en mensajes, logs y URL (§6, riesgo 5; RNF-41). Mensajes y logs corregidos en §8.5; la URL queda para OE4;
- sin bulkhead ni límite de concurrencia en las lecturas en paralelo (§4, RNF-21);
- el contrato v2 reemplazó al v1 en la misma URL sin versión. Aceptable mientras el único consumidor sea el BFF, que se despliega junto (U-13).

### 8.5 Correcciones aplicadas (etapa 2, 2026-12-13)

**[SPEC]**
Rama `fix/query-integration-reliability`. Cierra BP-01 a BP-03 y la parte de mensajes y logs de RNF-41 (riesgo 5 de §6). No cambia contratos: el JSON que consume la web y los códigos de estado previstos se mantienen.

| # | Cambio | Dónde | Evidencia |
| --- | --- | --- | --- |
| BP-01 | El plazo de `app.query.budget` se calcula antes de pedir las cuentas a consent-service, así que esa llamada se descuenta del total. Si el presupuesto se agota antes de leer a los proveedores, no se lanzan lecturas y todas las cuentas quedan «Desconocido»; la consulta no supera el plazo ni dispara el circuit breaker de 5 s del gateway. | `RemoteQueryReader` (`deadline()` antes de `consent.activeAccounts`) | `consentDelayCountsAgainstTheGlobalBudget`, `exhaustedBudgetInConsentSkipsProviderReads` |
| BP-02 | Un 401/403 de consent-service se propaga como 401/403 (`ResponseStatusException`) y el BFF pide iniciar sesión. Un 408/429/5xx o un timeout sigue siendo 503; otro 4xx se informa como 502. | `ConsentServiceClient` | `ConsentServiceClientTests.propagates401And403InsteadOfTurningThemInto503`, `RemoteQueryHttpTests.propagates401And403FromConsentServiceOverHttp` |
| BP-03 | Un fallo HTTP o de transporte de un proveedor marca solo a ese proveedor como no disponible (consulta parcial 200). Una excepción de deserialización o de programación falla la consulta completa con 500 en lugar de ocultarse para siempre como «proveedor caído». | `RemoteQueryReader.await`/`isProviderFailure`, `IntegrationServiceClient` (`ProviderReadException`) | `unexpectedAndAuthFailuresAreNotHiddenAsProviderUnavailable`, `RemoteQueryHttpTests.doesNotMaskDeserializationErrorFromIntegrationAsPartial200`, `ConsentServiceClientTests`, `IntegrationServiceClientTests` |
| RNF-41 | `MalformedProviderResponse`, `UnknownProviderAccountException`, el cuerpo `ProviderError` y los logs dejan de incluir el número de cuenta del proveedor. La ruta interna `/internal/integration/**` conserva el id en la URL: queda para la autorización por objeto de OE4 (§4). | `ProviderReads`, `UnknownProviderAccountException`, `IntegrationServiceClient` | `rejectsMismatchedAccountWithoutLeakingAccountNumbers` (sim-a y sim-b), `answers503WhenTheProviderDoesNotAnswer` |

**Tests:** 33 en query-service (antes 20) y 20 en integration-service (antes 18), en verde el 2026-12-13. `RemoteQueryHttpTests` arranca el contexto completo y cubre 401/403 de consent, 503 de consent y la consulta parcial con un proveedor caído.

**Verificación local:** ver §7.4 para el arranque con Compose y `resetData`. Para esta etapa alcanza con los tests (`./gradlew :backend:query-service:test :backend:integration-service:test`); no hace falta reconstruir imágenes porque no cambió ningún contrato.

### 8.6 Correcciones aplicadas (etapa 3, 2026-12-13)

**[SPEC]**
Rama `refactor/layering-and-contracts`, encima de `fix/query-integration-reliability` (etapa 2). Cierra BP-04 a BP-13 y, en consent-service, A-05, A-12 (parcial) y P5/P6 de la [propuesta de arquitectura](../consent-ms-build1/consent-service-architecture-proposal.md). El JSON que consume la web se conserva (enums con `@JsonValue`, fechas ISO-8601, mismos estados HTTP).

| # | Cambio | Dónde | Evidencia |
| --- | --- | --- | --- |
| BP-04 | Los tres servicios responden errores RFC 9457 `ProblemDetail` con un `code` estable. query-service estrena `QueryExceptionHandler` (`basePackageClasses = QueryController`): 503 `consent_unavailable`, 401/403 `authorization_rejected`, 400 `invalid_range`, 502 `unexpected_downstream`, 5xx `downstream_error`; integration-service reemplaza su `ProviderError` por `ProblemDetail` con `type=urn:interwallets:integration:<code>`, `provider`, `retryable` y `occurredAt`. | `QueryExceptionHandler`, `InternalIntegrationController` | `RemoteQueryHttpTests` (401/403, 503 `consent_unavailable`, 400 `invalid_range`), `IntegrationServiceApplicationTests` (404/503, `retryable`) |
| BP-05 | `GET /api/queries/movements` acepta `from`/`to` (instantes ISO-8601, inclusivos) y los propaga a integration-service; un rango invertido responde 400 sin llamar a nadie. El tope `app.query.max-movements` (2000 por defecto) recorta el historial ya ordenado, así que se conservan los más nuevos. | `QueryController`, `QueryReader`, `ProviderReads`, `IntegrationServiceClient`, `RemoteQueryReader`, `QueryProperties`, `MockQueryFixtures` | `relaysTheDateRangeToTheProviderReads`, `keepsTheNewestMovementsWhenTheCapIsReached`, `forwardsTheDateRangeToIntegration`, `rejectsAnInvertedDateRangeWithoutCallingDownstream`, `relaysTheDateRangeAsQueryParameters` |
| BP-06 | Los adaptadores HTTP (`SimA`, `SimB`, `SimC`) y el puerto de lecturas salen de `domain/port` y pasan a `infrastructure/adapter`; en `domain` quedan el puerto `ProviderAdapter` y las excepciones. | `integration/infrastructure/adapter` | compilación + tests de adaptadores movidos al paquete destino |
| BP-07 | 408 y 429 → `ProviderUnavailableException` (503, reintentable); 401/403 → `ProviderCredentialsException` (502); 5xx → `provider_error`; otro 4xx → `MalformedProviderResponse`. | `ProviderReads` (`call`), `ProviderCredentialsException` | `classifiesThrottlingTimeoutsAndRejectedCredentials` |
| BP-08 | `QueryResponses` usa enums (`ProviderAvailability`, `MovementKind`, `MovementStatus`, `BalanceType`) e `Instant`; la serialización conserva los strings de la web (`ok|unavailable`, `credit|debit`, `completed`) y las fechas ISO-8601. `MovementOrder` compara instantes, no textos. | `QueryResponses`, `MovementOrder`, `BalanceTotals`, `MockQueryFixtures` | `MovementOrderTests.comparesInstantsNotText`, `convertsAmountsToTheMinorUnit` |
| BP-09 | `POST /api/consent/providers/{id}/link` responde 201 con `Location: /api/consent/providers/{providerId}` al crear; el BFF reenvía `Location`. | `ConsentProviderController`, `apps/web/app/api/bff/[...path]/route.ts` | `ConsentProviderApiTests` (con Docker) |
| BP-10 | Se eliminan `/api/queries/accounts/{id}/balance` y `/movements` (leían todas las cuentas para devolver una y ninguna pantalla los usaba), sus entradas en la allowlist del BFF y su test. | `QueryController`, `apps/web/lib/server/bff-routes.ts` | `bff-routes.test.ts` rechaza las rutas retiradas |
| BP-11 | `ProviderAdapterConfiguration` inyecta `RetryRegistry` y `CircuitBreakerRegistry`: si falta el registro, el servicio no arranca en lugar de usar valores por defecto. | `ProviderAdapterConfiguration` | `bindsTheResilienceInstancesOfEachProvider` (con Docker) |
| BP-12 | Se quitan `resilience4j.timelimiter` y `resilience4j.bulkhead` de integration-service: no tenían efecto y sugerían una protección inexistente. | `integration-service/application.yml` | — |
| BP-13 | Un solo `CallContext.CORRELATION_ID` en query-service; `Clock` inyectado en `InternalIntegrationController`; `@RequestMapping("/internal/consent")` de clase en `InternalConsentController`. | `CallContext`, `DownstreamHeaders`, `QueryController`, `IntegrationServiceApplication`, `InternalConsentController` | `IntegrationServiceClientTests`, `ConsentServiceClientTests` |
| A-05 | Las invariantes salen del servicio al agregado: `Consent.authorizes(scope, now)` y `ProviderLink.expireIfLapsed(linked, now)`. | `Consent`, `ProviderLink`, `ProviderLinkService` | `ProviderLinkLifecycleTests` |
| A-12 / P5 | `ProviderView.status`/`scope` pasan a enums (`LinkState`, `ConsentScope`) con `@JsonValue`; `link` responde 201 + `Location`. La simetría de rutas (`DELETE .../link`) queda pendiente porque la web usa `DELETE /api/consent/providers/{id}`. | `ProviderView`, `LinkState`, `ConsentScope`, `ConsentProviderController` | `ConsentProviderApiTests` (con Docker) |
| P6 #19 | Un único `/health-secured` en `common-security` por auto-configuración (`@ConditionalOnMissingBean`, nombre desde `spring.application.name`); se borran las cinco copias. El gateway es WebFlux y desactiva el probe compartido (`app.health-secured.enabled=false`) porque `@PreAuthorize` reactivo exige devolver un `Publisher`. | `HealthSecuredEndpointAutoConfiguration`, `HealthSecuredController` | `GatewaySecurityTests` (gateway), tests de seguridad de los servicios |
| P6 #20 | Piloto de ArchUnit en consent-service (`archunit-junit5` 1.5.1): `domain` no importa `application`/`api`/`infrastructure`; `application` no importa `infrastructure`; `api` no importa `infrastructure` (se excluye `api.mock`, que usa `MockWalletStore` hasta apagar el mock). | `ConsentArchitectureTests` | 3 tests |
| B-10 | CI verifica `docker version`/`docker info` antes de los tests y falla si algún XML de resultados tiene tests saltados. | `.github/workflows/ci.yml` | — |
| B-12 | Se mantiene el comportamiento actual: bajar de `TRANSFER` a `READ` exige revocar y volver a vincular. Queda como decisión del equipo, documentada en la revisión v1. | `ProviderLinkService` | — |

**Tests:** query-service 37 (antes 33), integration-service 21 (antes 20), consent-service 35 (antes 30) y common-security 11; `.\gradlew.bat build` en verde el 2026-12-13. Sin Docker, los tests con Testcontainers se saltan (17 en consent, 7 en integration, 1 en gateway, 4 en audit, 6 en transfer): son 133 en total, 35 saltados.

**Compatibilidad con la web:** sin cambios en los componentes; la allowlist del BFF pierde dos rutas que nadie usaba y gana el reenvío de `Location`. `pnpm test:web` en verde para `bff-routes.test.ts`.

## 9. Siguientes pasos

**[SPEC]**
- **Cierre del incremento 1:** hecho (§7); falta repetir la prueba de punta a punta y etiquetar la versión.
- **Buenas prácticas (§8):** BP-01 a BP-13 aplicados en las etapas 2 y 3 (§8.5, §8.6).
- **Incremento 2 (resiliencia):**
  - alinear tiempo de espera, reintentos y plazo de query-service;
  - bulkhead;
  - RF-17 y RF-20 con el catálogo de capacidades;
  - métricas RF-47;
  - correlation id en integration-service.
- **Seguridad (OE4):**
  - correspondencia usuario ↔ titular;
  - autorización por objeto en el endpoint interno de integration-service;
  - quitar el número de cuenta de la ruta interna (mensajes y logs ya corregidos en §8.5).

## 10. Historial de cambios

**[NOTE]**
- 1.7.0 · §8.6: etapa 3 aplicada (BP-04 a BP-13, A-05/A-12/P5/P6, B-10 y la decisión sobre B-12) con sus tests; «Siguientes pasos» actualizado.
- 1.6.0 · §8.5: etapa 2 aplicada (BP-01 a BP-03 y RNF-41) con sus tests; «Siguientes pasos» actualizado.
- 1.5.0 · §8: revisión de buenas prácticas de API y Java (BP-01 a BP-13); «Siguientes pasos» e «Historial» pasan a §9 y §10.
- 1.4.1 · Enlaces ajustados a la carpeta `query-and-integration-ms-build1/` y al plan completo.
- 1.4.0 · §7.4: `/sim-admin` con `Content-Type` y parámetros opcionales; conflicto de V3 con `integration/balances` en la base local.
- 1.3.0 · Se integra el plan de cierre del incremento 1 como §7 (estado, orden de movimientos, semillas relativas, verificación); se borra el archivo aparte. Evidencia de tests actualizada.
- 1.2.0 · Riesgo 3 (semillas) corregido.
- 1.1.0 · Riesgo 4 (orden de movimientos) corregido.
- 1.0.0 · Análisis después de las fases 0–7 de la opción C y de la prueba de punta a punta del equipo.
