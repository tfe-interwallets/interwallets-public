# Integración 4 · Diseño de Transferencias entre cuentas propias
**Version 0.2.1** · InterWallets · 2026-12-15 · Decisiones de integración

## AI READING INSTRUCTION

Leé `[SPEC]` para las decisiones acordadas y `[NOTE]` para el contexto. Tratá `[?]` como propuestas técnicas pendientes de aprobar. Este documento describe el diseño objetivo. La evidencia de implementación está en el [informe de fase 6](integration-4-verification.md).

---

## 1. Objetivo y límites

**[SPEC]**
Demostrar una transferencia simulada entre cuentas distintas de un mismo titular y moneda, dentro de un proveedor o entre A y B. Exigir confirmación explícita, sin comisión ni conversión. Excluir terceros y reservar C para la evaluación de extensibilidad. Conservar el acceso por la web, el BFF y el gateway y la separación actual de microservicios. La aprobación del diseño y el permiso para modificar módulos del equipo son decisiones separadas.

**[NOTE]**
El TFM (documento interno del equipo) define la misma moneda en RES-03 y RF-21/22. El anexo D.5 ilustra ARS. Mantener esa demostración y probar también USD. La [especificación previa](integration-4-transfer-service-spec.md) y las pruebas con dobles cubren el núcleo. En la base `2dc66a5` el envío HTTP todavía depende de la demo en memoria.

## 2. Alternativas consideradas

**[SPEC]**
| Decisión | Elección y motivo | Alternativas descartadas y coste |
| --- | --- | --- |
| Cuentas | Agregar cuentas de prueba por titular y conservar las existentes | Cambiar B10001 rompe escenarios en USD. Aprovisionar usuarios dinámicamente excede RF-08. |
| Consentimiento | Elegir el alcance al vincular y permitir ampliarlo después | Otorgarlo por defecto concede permisos de más. Solicitarlo solo al enviar interrumpe la confirmación. |
| Identidad | Keycloak con TOTP para el usuario y Client Credentials para tareas restringidas | Repetir contraseña carece de segundo factor. Guardar tokens personales ata la recuperación a la sesión. |
| Ejecución | Transfer orquesta y utiliza los adaptadores de Integration | Acceso directo duplica adaptadores. Escrituras íntegramente por Kafka complican la confirmación síncrona. |
| Auditoría | Audit consume también `transfer.events` | Duplicar publicaciones o agregar un intermediario exige coordinar dos entregas. |
| Consultas | La web vuelve a consultar Query inmediatamente y Kafka sincroniza datos almacenados cuando corresponda | Calcular saldos en Transfer duplica responsabilidades. Depender solo de eventos retrasa la actualización visible. |

## 3. Cuentas, autorización y confirmación

**[SPEC]**
- Conservar A-0001 ARS, A-0002 USD, B10001 USD y B10002 EUR. Agregar A-0003 y B10003 en ARS para el titular principal. Crear juegos independientes para un segundo operador y un perfil de consulta. Cada proveedor reconoce la titularidad externa. Consent vincula solo las cuentas verificadas del sujeto autenticado.
- Ofrecer `READ` inicialmente y `TRANSFER` por autorización explícita. Al ampliar permisos, actualizar cuentas sin duplicar vínculos ni cambiar identificadores existentes. Exigir rol habilitado y consentimiento vigente para ambas cuentas mediante `GET /internal/consent/accounts?scope=TRANSFER`. Rechazar dos alias del mismo proveedor y cuenta externa.
- Requerir verificación reforzada reciente para vincular, ampliar permisos y confirmar transferencias. Configurar TOTP en Keycloak con vigencia reforzada de 300 segundos configurable. Cada envío requiere confirmación, incluso dentro de esa ventana. Las consultas ordinarias siguen sujetas a identidad, titularidad y permisos.
- Las tareas automáticas usan identidad técnica de Transfer con permisos mínimos y exclusivamente para órdenes existentes. Esa identidad no puede iniciar órdenes. Las tareas no almacenan tokens personales. Si el consentimiento deja de estar vigente, bloquear nuevas operaciones y consultas externas que lo requieran.

**[?]**
Agregar los datos de cada simulador mediante migraciones nuevas y actualizar la restauración de datos sintéticos. Sincronizar vínculos existentes al reconfirmar el alcance, sin ampliar permisos silenciosamente. Validar en backend el nivel alcanzado y la antigüedad efectiva del segundo factor. Verificar que refrescar el token no reinicie ese plazo. Conservar el borrador durante la redirección y volver a confirmar si cambia el contenido.

## 4. Envío y recuperación

**[SPEC]**
La web filtra destinos compatibles y muestra la moneda en formulario, confirmación, comprobante, avisos e historial. Si no hay destino válido, explicar el motivo. Transfer determina la moneda desde las cuentas y valida saldo, capacidad y autorización antes de operar. El proveedor controla los fondos de manera atómica al debitar.

**[?]**
Conservar `GET /api/transfers` para historial propio, `POST /api/transfers` con `account`, `destination`, `cents` e `Idempotency-Key` UUID y `POST /api/transfers/{id}/check` para verificación. Añadir moneda a cada orden devuelta. Usar identificadores vinculados y centavos para ARS, USD y EUR. Separar consulta de saldos del historial en la web. Conservar la clave ante respuesta perdida, incluso al recargar. Consultar primero la orden existente por sujeto y clave tras autenticar al solicitante. La misma solicitud devuelve el estado conocido. Cambiar su contenido devuelve 409. Una nueva ejecución exige validar todos los permisos.

**[SPEC]**
Transfer persiste orden, registros de idempotencia, operaciones y outbox con transacciones locales. Las llamadas externas ocurren fuera de esas transacciones. Integration normaliza débito, crédito, devolución y consulta por referencia. Cada escritura tiene una referencia estable propia y la devolución identifica el débito original. Los simuladores persisten resultado, saldo y movimiento atómicamente, deduplican por referencia y rechazan contenido incompatible. A conserva importes decimales y B unidades menores.

| Evidencia | Acción |
| --- | --- |
| Débito rechazado | Rechazar con motivo y evitar el crédito. |
| Débito confirmado | Ejecutar un solo crédito. |
| Crédito confirmado tras débito | Completar y conservar las referencias de ambos movimientos. |
| Crédito rechazado definitivamente | Devolver el débito una sola vez. Cerrar como rechazada al confirmar la devolución. |
| Resultado incierto de cualquier paso | Mantener pendiente, verificar por referencia manual y automáticamente con esperas crecientes acotadas, sin límite de consultas autorizadas. |
| Sin evidencia de envío tras una caída | Conservar la referencia. Una consulta sin registro no autoriza repetir una escritura ni compensar. |

**[?]**
Si vence o se revoca el consentimiento con fondos debitados, preservar el estado local, alertar y suspender accesos externos afectados. Reanudar por consulta de la misma referencia tras recuperar autorización válida y comprobar titularidad. Si una devolución falla definitivamente o nunca aparece evidencia, mantener pendiente y escalar a revisión con trazabilidad. Evitar reenvíos automáticos de escrituras. El plazo de alerta y los límites de espera quedan a criterio de implementación y se calibran en el piloto.

**[SPEC]**
- Confirmación por orden (RF-23). Crear en la revisión previa una intención breve vinculada a usuario, cuentas, moneda, importe y clave. Al pulsar Confirmar, enviar su identificador al backend. Rechazar un envío nuevo sin intención válida aunque el TOTP siga vigente. Consumir la intención en la transacción de registro y permitir la recuperación idempotente de una orden ya creada. Si caduca o cambia el borrador, repetir la revisión. Esta protección vincula los datos revisados al envío y no acredita por sí sola un gesto humano.
- Revocación parcial (RF-05/06). Bloquear las llamadas al proveedor afectado. Antes de un crédito nuevo, exigir ambos permisos. Si ya hubo débito y existe rechazo definitivo del crédito, permitir devolver al origen cuando su autorización siga vigente, aunque el destino se haya revocado. Ante crédito incierto, mantener pendiente sin devolver. Al renovar, verificar primero lo ya enviado y permitir la recuperación de la misma orden. Si falta iniciar el crédito tras la renovación, exigir nueva confirmación reforzada antes de ejecutarlo, sin repetir el débito. Si el permiso del origen está revocado, suspender la devolución hasta recuperarlo. Bloquear el débito antes de iniciarlo si falta cualquiera de los dos permisos.

## 5. Query, eventos y auditoría

**[SPEC]**
El historial y estado de la orden corresponden a Transfer. El proveedor mantiene el saldo y sus movimientos. Query consolida la información conservando moneda, tipo de saldo, fecha y procedencia. La web vuelve a consultar Query al recibir el resultado del envío o de la verificación. Un fallo de lectura no cambia el resultado de la orden ni provoca un nuevo envío.

| Resultado | Actualización visible |
| --- | --- |
| Completada o compensada | Refrescar saldos y movimientos de ambas cuentas. Mostrar la devolución cuando corresponda. |
| Rechazada antes de debitar | Mostrar el motivo sin modificar saldos localmente. |
| Pendiente | Mostrar incertidumbre, consultar datos autorizados disponibles y habilitar verificación manual. |
| Proveedor sin respuesta | Marcar datos parciales, antiguos o desconocidos. Evitar presentar un saldo ausente como cero. |

**[NOTE]**
La web ya consume `/api/bff/balances` y `/api/bff/movements`. Query expone `/api/queries/balances`, `/api/queries/movements` y consultas por cuenta en `/api/queries/accounts/{accountId}/balance` y `/movements`. En la base revisada no se identificó caché de resultados en Query. El evento actual tampoco incluye identificadores de cuentas para invalidación selectiva.

**[?]**
Consultar al entrar de nuevo en la pantalla y actualizar periódicamente las órdenes pendientes visibles mediante lectura del historial propio. Al detectar una transición, refrescar Query. Detener la consulta periódica al salir o finalizar. Si Query incorpora caché o proyecciones, invalidar al debitar, completar o compensar y tolerar repeticiones y desorden. Antes de activar ese consumidor, acordar cómo identificar las entradas afectadas con datos mínimos. Evitar agregar caché solo para justificar un consumidor.

**[SPEC]**
Audit mantiene `audit.events` y consume independientemente `transfer.events`. Conservar los tipos `TransferCreated`, `TransferDebited`, `TransferPendingVerification`, `TransferCompleted`, `TransferCompensationStarted`, `TransferCompensated` y `TransferRejected`. Usar el contrato existente con `eventId`, `orderId`, `sequence`, `type`, `schemaVersion`, `occurredAt`, `source`, `correlationId` y `payload`. Validar productor autorizado y esquema, deduplicar por evento y reconstruir por secuencia de orden. Excluir credenciales y datos personales innecesarios. La entrega es al menos una vez y la indisponibilidad de Audit no bloquea la operación.

## 6. Evidencia de aceptación

**[SPEC]**
| TFM | Prueba y resultado esperado |
| --- | --- |
| RF-03 a RF-06, RF-48/49, RNF-36 | Rechazar cuenta ajena, vínculo READ, revocado o vencido, segundo factor ausente o caducado e intento de iniciar con identidad técnica. Cero escrituras externas. |
| RF-21 a RF-24, RF-31/32 | Probar A-0001 a B10003, A-0001 a A-0003 y A-0002 a B10001, también en sentido inverso. Bloquear monedas distintas, alias y confirmación ausente. |
| RF-25 a RF-30, RNF-09 a RNF-12 | Repetir solicitud, competir por saldo insuficiente, perder respuesta tras acreditar, reiniciar, verificar manual y automáticamente y compensar un rechazo definitivo. Comparar saldo inicial y final por moneda y movimientos por referencia. |
| RF-41/42/44/46, RNF-46 | Interrumpir Kafka, recuperar eventos, probar duplicados y desorden, descartar productor no autorizado y reconstruir por correlación. Simular fallo de Query sin repetir la transferencia. |

**[NOTE]**
Ejecutar pruebas de contrato, PostgreSQL y Kafka aislados y recorridos con Playwright, Keycloak, gateway y proveedores sintéticos. Exigir evidencia en órdenes persistentes, movimientos de los simuladores y Auditoría. La demostración en memoria anterior permanece separada.

## 7. Preparación y recuperación del envío

**[SPEC]**

Consent devuelve el titular en la verificación interna de una cuenta autorizada. Transfer prepara el token y la firma antes de registrar el intento. Si falla la obtención del token técnico, el crédito o la devolución quedan sin enviar y se reprograman con la misma referencia. La recuperación vuelve a comprobar los permisos.

Consent, Transfer e Integration usan `app.security.otp-max-age` en segundos. Compose toma `TRANSFER_OTP_MAX_AGE` con valor predeterminado 300. La vigencia se calcula desde el segundo factor firmado y es independiente del vencimiento del token.

Solo la respuesta explícita de Integration `{"status":"NOT_DISPATCHED","rejection":"recent_otp_required"}` ante un débito nuevo permite descartar el intento y exigir `RECONFIRM` sobre la misma orden. El usuario debe volver a revisar y confirmar con un factor vigente. Un error HTTP genérico, una respuesta perdida o una consulta sin comprobante mantienen la incertidumbre. En esos casos se consulta la referencia sin repetir la escritura ni compensar por falta de evidencia.

### Contrato de simuladores

**[SPEC]**

Los simuladores requieren `X-Holder` en débito, crédito, devolución y consulta. Integration obtiene ese valor del permiso firmado para escrituras y envía también `X-Order-Id` para correlación. Los datos siguientes son sintéticos.

| Simulador | Ruta base | Titular de ejemplo | Cuerpo de ejemplo para una operación de ARS 100 |
| --- | --- | --- | --- |
| A | `/accounts/A-0001` | `customer-1` | `{"amount":100.00,"currency":"ARS","reference":"d48f48cc-0b92-4970-9709-d87dfa6a702d"}` |
| B | `/v1/wallets/B10003` | `customer-2` | `{"amountMinor":10000,"ccy":"ARS","ref":"e727c81d-936e-47a8-86cc-a38291d3336d"}` |

Agregar `/debit`, `/credit` o `/refund` para POST con JSON. Para devolver, incluir `originalDebit` con la referencia del débito confirmado y usar una referencia nueva para la devolución. Consultar con GET en `/operations/{reference}`. Conservar la referencia al consultar o reproducir la misma operación. La prueba aislada de Playwright accede por Integration y mantiene los puertos de los simuladores cerrados al host.

## 8. Historial de cambios

**[NOTE]**
- 0.2.1 · Fase 7.1. Preparación previa, reconfirmación por vencimiento del factor y contratos de titularidad.
- 0.2.0 · Confirmación por intención y revocación por proveedor acordadas. [Plan de integración](integration-4-integration-plan.md).
- 0.1.0 · Diseño propuesto tras la selección de alternativas. Pendiente de aprobación antes de planificar la implementación.
