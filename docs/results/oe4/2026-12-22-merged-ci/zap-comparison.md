# OE4 · Comparación de los seis informes de ZAP
**Version 1.0.0** · InterWallets · 22/12/2026 (Argentina)

---

## AI READING INSTRUCTION

Leé `[SPEC]` para los resultados, `[BUG]` para el hallazgo que bloquea el DAST, `[NOTE]` para el alcance y `[?]` para las decisiones pendientes.

---

## 1. Ejecuciones comparadas

**[SPEC]**
| Campo | Línea base | Revisión integrada |
|---|---|---|
| Ejecución | [49960424525](https://github.com/tfe-interwallets/interwallets/actions/runs/49960424525) | [51208655184](https://github.com/tfe-interwallets/interwallets/actions/runs/51208655184) |
| Revisión | 1c3afd7 | 7a82a89 (= 4b6441e + documentación de OE6) |
| ZAP | 2.17.1 | 2.17.1 |
| Perfil | Stack desechable `*.localhost`, `TRANSFER_MODE=off`, escaneo activo de 8 min por servicio, un usuario autenticado a través del gateway | Igual |
| Reglas | `.zap/rules.tsv` sin reglas | 10037 y 40042 en `FAIL`, 10038 y 10202 en `WARN`. `-I` ignora las advertencias, no los `FAIL` |
| Resultado del trabajo | Correcto | **Fallido** por 40042 en tres informes |

## 2. Totales por informe

**[SPEC]**
| Informe | Altas | Medias | Bajas | Informativas |
|---|---:|---:|---:|---:|
| Web | 0 → 0 | 2 → 2 | 5 → 4 | 6 → 6 |
| Auditoría | 0 → 0 | 1 → 1 | 1 → 2 | 2 → 3 |
| Consentimiento | 0 → 0 | 0 → 0 | 1 → 2 | 2 → 3 |
| Integración | 0 → 0 | 1 → 1 | 1 → 2 | 2 → 3 |
| Consultas | 0 → 0 | 1 → 1 | 1 → 2 | 2 → 3 |
| Transferencias | 0 → 0 | 0 → 0 | 2 → 3 | 2 → 3 |
| **Suma por informe** | **0 → 0** | **5 → 5** | **11 → 15** | **16 → 21** |

**[NOTE]**
El [detalle por regla e informe](zap-rules.csv) conserva las instancias de cada ejecución. Las sumas cuentan apariciones por informe, sin deduplicar recursos.

## 3. Tratamiento por regla

**[SPEC]**
| Regla | Antes → después | Tipo de cambio | Estado |
|---|---|---|---|
| 10037 X-Powered-By | 5 → 0 en web | Corrección (`poweredByHeader: false`) | Cerrada |
| 40042 Actuator | 3 → 3 (mismo `GET /actuator/health` del gateway) | Corrección parcial | Ver [BUG] |
| 10038 CSP | 5 → 5 en web | Sin cambio en esta revisión | Corregida en la rama `fix/web-csp`, pendiente de integrar |
| 10202 CSRF | 3 → 3 en web, formulario de acceso | Sin cambio en la página. Control de origen acreditado | [Decisión pendiente](csrf-review.md) |
| 100000 503 | 1 → 3 en `GET /api/transfers/accounts` | Comportamiento esperado | Ver nota |
| 100001 Content-Type inesperado | 0 → 35 en las cinco API | Cambio de cobertura | Sin riesgo: respuestas de error sin cuerpo JSON |
| 10104 User Agent Fuzzer | 0 → 25 en las cinco API | Cambio de cobertura | Informativa |
| 90004, 10063 cabeceras de aislamiento | Iguales | Sin cambio | Riesgo aceptado del prototipo, con la CSP |

**[BUG]**
40042 hace fallar el DAST semanal. La corrección de #58 funciona: en 1c3afd7 la respuesta exponía `components` y la lista de servicios de Eureka. En 7a82a89 solo devuelve `{"groups":["liveness","readiness"],"status":"UP"}`. ZAP marca cualquier health de Actuator accesible sin credenciales, así que `show-details: never` no basta para cerrar la regla. El gateway no se publica en Caddy, y ZAP lo alcanza porque escanea dentro de la red de Compose.

**[?]**
Opciones para el equipo:
1. **Recomendada:** mover el Actuator del gateway a un puerto de gestión interno (`management.server.port`), fuera del puerto que reciben el BFF y ZAP, y ajustar el `healthcheck` del gateway en `deploy/compose.yml` y en las variantes TLS. Requiere un ensayo del stack con Docker.
2. Pasar 40042 a `WARN` en `.zap/rules.tsv`, documentando que solo se expone el estado y que el gateway no es público.

**[NOTE]**
503 en transferencias: con `TRANSFER_MODE=off` no se crea la operación persistente y `TransferController` responde 503 `transfers_unavailable` a propósito, sin recurrir a datos en memoria. Es un GET sin efectos. La explicación anterior, que atribuía el 503 a un fallo de Consentimientos, no corresponde a este perfil. El aumento de 1 a 3 instancias se debe a las variantes de parámetros que prueba ZAP.

**[NOTE]**
Las rutas distintas con alertas pasaron de 30 a 122 en Transferencias y de 44 a 152 en Consentimiento. Las alertas nuevas son de error de cliente y de tipo de contenido, sobre las variantes que genera ZAP. No aparecen altas ni medias nuevas.

## 4. Historial

**[NOTE]**
- 1.0.0 · Comparación de la revisión integrada con la línea base del 17/12.
