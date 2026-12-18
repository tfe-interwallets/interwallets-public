# Integración 4 · Requisitos y evidencias de aceptación
**Versión 0.5.0** · InterWallets · 2026-12-17

---

## AI READING INSTRUCTION

Leé `[SPEC]` para identificar el alcance y los criterios acordados y `[BUG]` para fallos verificados. Usá `[NOTE]` como contexto y tratá `[?]` como propuesta o dependencia pendiente de validar. Consultá el [informe de verificación](integration-4-verification.md) para conocer los resultados locales y sus límites.

[Análisis previo](integration-4-front-simulators-spec-analysis.md) · [Especificación](integration-4-transfer-service-spec.md) · [Plan por fases](integration-4-full-plan.md) · **Matriz de requisitos**

---

**[NOTE]**
La referencia oficial es *Documento Final.docx* de OneDrive personal. Esta ficha conserva la comparación histórica de la Entrega 3. Línea de base en `d459de6`. La evidencia corresponde a pruebas del módulo con proveedores de prueba, PostgreSQL y Kafka aislados. El cumplimiento integral del TFM requiere las comprobaciones de la última columna.

Para el estado de la integración y la evaluación del TFM, consultar la [matriz actualizada y evidencias del bloque 3](transfer-evidence.md). La tabla siguiente conserva los resultados anteriores a la integración.

## 1. Alcance y evidencia local de fase 6.1

**[SPEC]**
| Referencia | Evidencia local y límites | Evidencia externa pendiente |
| --- | --- | --- |
| RES-03, CU-06/07, RF-21 a RF-32 | Órdenes propias, rechazo de cuentas equivalentes, moneda distinta e importes inválidos, historial y verificación. El envío persistente se ejercita desde la aplicación Java | Confirmación explícita en web y saldos y movimientos de A y B |
| RF-03 a RF-06, RF-48/49, RNF-36 | MVC valida identidad y permisos del token. El doble deniega cuentas ajenas o inexistentes. No distingue consentimiento vencido, READ ni antigüedad de la autenticación | Titularidad, vínculos READ y vencidos, emisión del token y verificación reforzada reciente |
| §4.2.2, RNF-09 a RNF-12 | Atomicidad, concurrencia, idempotencia y recuperación tras caída | Operaciones atómicas e idempotentes en proveedores |
| RF-29 | Timeout después del crédito, persistencia del pendiente y resolución sin devolución duplicada | Consulta por referencia con resultado concluyente |
| RF-41/42/46, RNF-46 | Trazar siete eventos, correlación, secuencia y reenvíos con identidad estable | Origen autorizado, deduplicación y tratamiento del desorden por consumidores |
| §3.3.5 y §3.3.6, RF-47, RNF-20 y RNF-22 a RNF-24 | Piloto local por escenario, con mediana, p95 y aserciones de intentos. La recuperación mide la consulta que obtiene evidencia, sin incluir la espera programada | Coste del gateway y evaluación de usuarios sobre tiempos, ayuda, errores e interpretación |
| RNF-29 a RNF-32 y RNF-45 | Testcontainers, informes JUnit y cobertura JaCoCo. Falta verificar el análisis estático y de dependencias | Contrastar resultados del conjunto y resolver hallazgos altos o críticos |

## 2. Escenarios reproducibles

**[SPEC]**
Con USD 480 de origen y USD 9.876,54 de destino, enviar USD 100. En éxito se esperan USD 380 y USD 9.976,54. Si el crédito se rechaza definitivamente y se devuelve el débito, ambos saldos vuelven al inicio. En ambos casos el total final es USD 10.356,54.

- Perder la respuesta tras acreditar. Dos verificaciones inconclusas y un reinicio deben conservar una orden pendiente, un débito, un crédito y cero devoluciones. Al confirmar, esperar un único cierre exitoso.
- Lanzar dos órdenes diferentes de USD 300 sobre USD 480. El doble debe impedir el segundo débito que exceda fondos. Repetir en el proveedor antes de afirmar que existe protección contra sobregiros de extremo a extremo.
- Consultar en paralelo desde la web y la tarea automática. Ante rechazo definitivo, comprobar una única devolución, los dos eventos de cierre en secuencia y ninguna nueva escritura al volver a consultar.
- Interrumpir Kafka y restablecerlo. Comprobar que cada evento persistido llega al menos una vez y que un reenvío conserva el identificador. Ninguna repetición del publicador modifica saldos.

### Regresiones de la fase 6.1

**[NOTE]**
| Referencia | Comprobación | Límite |
| --- | --- | --- |
| RF-25 | `TransferExecutionTests` recupera la orden original tras desvincular el destino, detecta un importe modificado y deniega una solicitud nueva | La demo HTTP mantiene su propio almacén |
| RF-26, RF-29, RNF-12 | `TransferMigrationTests` actualiza una base V1 con datos, recupera dos créditos por referencia y verifica las primeras secuencias de Outbox | Una orden sin etapa verificable requiere revisión |
| RF-27, RF-49 | `TransferRecoveryTests` comprueba que la pérdida del destino tras el débito impide acreditar y compensar sin evidencia | La renovación de permisos y la reconfirmación se validan en la integración |
| RF-41, RNF-29 | `OutboxPublisherTests` comprueba la pérdida de reserva antes y después del envío | Se conserva la entrega al menos una vez |

## 3. Medición y límites

**[?]**
Registrar configuración, escenario, muestra, mediana, p95, errores, intentos y tiempo de recuperación. Fijar umbrales tras el piloto. Distinguir tiempos de dobles y proveedores. Excluir datos identificativos de las evidencias.

**[NOTE]**
La [guía de activación](activation-lab.md) y las [evidencias del bloque 3](transfer-evidence.md) recogen las verificaciones posteriores de titularidad, identidad, integración y auditoría.

## 4. Historial de cambios

**[NOTE]**
- 0.5.0 · Identificación del documento oficial y del alcance histórico de la tabla.
- 0.4.0 · Enlace al cierre de integración. RF-08 corresponde al alta de usuario y queda fuera de la prueba del segundo factor.
- 0.3.0 · Trazabilidad de las regresiones de migración, permisos e idempotencia.
- 0.2.0 · Separación de evidencia local, límites y validaciones del equipo.
- 0.1.0 · Matriz inicial para planificar y verificar el incremento.
