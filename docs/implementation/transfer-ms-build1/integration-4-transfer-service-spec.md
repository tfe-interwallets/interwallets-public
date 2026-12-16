# Integración 4 · Especificación de Transfer Service
**Version 0.3.0** · InterWallets · 2026-12-15 · Fase 6.1

---

## AI READING INSTRUCTION

Leé `[SPEC]` para identificar el alcance y los criterios acordados y `[BUG]` para fallos verificados. Usá `[NOTE]` como contexto y tratá `[?]` como propuesta o dependencia pendiente de validar. Consultá el [informe de verificación](integration-4-verification.md) para conocer los resultados locales y sus límites.

[Análisis previo](integration-4-front-simulators-spec-analysis.md) · **Especificación** · [Plan por fases](integration-4-full-plan.md) · [Matriz de requisitos](integration-4-requirements-gap-analysis.md)

---

## 1. Contrato público

**[NOTE]**
La demo sigue activa por defecto. El registro y el envío persistentes se prueban desde la capa de aplicación. Con la demo desactivada, GET y POST de envío responden 503 hasta que exista un adaptador persistente de `TransferOperations`. La consulta persistente mediante `/check` requiere los dos puertos externos y devuelve el historial del titular con un mapa de saldos vacío.

**[SPEC]**
- Mantener las rutas y los DTO de `TransferResponses.java`.
- Obtener el titular del JWT y filtrar por titular el historial y la verificación.
- Usar `accounts:read` en lectura y `transfers:write` en envío y verificación, según el controlador actual.

- `GET /api/transfers` devuelve `TransferSnapshot` con saldos en centavos e historial propio del más reciente al más antiguo. Un saldo no disponible no equivale a cero.
- `POST /api/transfers` recibe `Idempotency-Key` y un borrador con `account`, `destination` y `cents`. Ejemplo sintético de USD 100 con identificadores locales de prueba y `cents = 10000`. La moneda surge de las cuentas. Validar importe positivo, cuentas distintas, titularidad, consentimiento vigente, moneda común y verificación reforzada reciente antes de autorizar un nuevo envío.
- `POST /api/transfers/{id}/check` consulta una operación propia. Una orden terminal conserva su resultado. Ambos POST devuelven `TransferResult` con `snapshot` y `transfer`. Mantener `completed`, `pending` y `rejected`, con causa `balance` o `provider` cuando corresponda.

**[?]**
Propuesta HTTP. Conservar 400 para clave o borrador inválidos y 404 para orden inexistente o ajena. Aplicar 401 por ausencia de autenticación, 403 por permisos insuficientes y 409 si cambia el contenido con la misma clave. Alinear los errores con el BFF antes del despliegue. No presentar una dependencia caída antes del envío como rechazo financiero.

## 2. Orquestación y recuperación

**[SPEC]**
Guardar orden, etapas, idempotencia y primer evento en una transacción local. La misma clave del mismo usuario y el mismo contenido devuelven la orden existente.

**[SPEC]**
La clave es única por sujeto. El hash SHA-256 incluye origen, destino, importe en centavos y moneda. La correlación puede cambiar entre intentos. Si cambia el contenido se lanza `IdempotencyConflictException` antes del débito.

**[SPEC]**
Puerto interno de Transfer para debitar, acreditar y consultar por referencia estable de etapa. El doble diferencia confirmación, rechazo definitivo e incertidumbre. Distinguir una devolución del crédito de destino. No definir unilateralmente una ruta HTTP ajena. Una referencia desconocida o una consulta sin respuesta no demuestran rechazo.

**[SPEC]**
| Evidencia | Acción | Resultado visible |
| --- | --- | --- |
| Débito rechazado | Cerrar sin acreditar | Rechazada |
| Débito incierto | Verificar el débito antes de avanzar | Pendiente |
| Débito confirmado | Registrar DEBITED y preparar un crédito | Pendiente hasta confirmar |
| Crédito incierto | Consultar sin repetir ni devolver | Pendiente |
| Crédito confirmado | Cerrar COMPLETED | Completada |
| Crédito definitivamente descartado | Registrar COMPENSATING y devolver al origen | Pendiente |
| Devolución incierta o fallida | Conservar la incidencia y verificar sin repetir a ciegas | Pendiente |
| Devolución confirmada | Cerrar REJECTED con evidencia de la devolución | Rechazada |

**[SPEC]**
- Ofrecer verificación manual y automática con las mismas reglas.
- Aumentar el intervalo hasta un máximo configurable y mantenerlo sin límite de consultas. Persistir la próxima consulta para continuar tras un reinicio.
- Consultar por referencia sin repetir la operación monetaria. Detener las consultas de esa etapa al obtener evidencia concluyente.
- Devolver fondos únicamente cuando exista certeza de que el crédito no se aplicó ni podrá aplicarse después.

**[SPEC]**
Reservar trabajo con vencimiento y versión. Confirmar la intención antes de invocar al proveedor, fuera de la transacción SQL. Si el proceso cae entre la llamada y el registro de respuesta, consultar la referencia antes de decidir. Ignorar respuestas obsoletas. No almacenar el JWT para tareas en segundo plano. Si otra verificación ya reservó la orden, devolver el estado persistido.

## 3. Eventos de dominio

**[SPEC]**
Publicar en `transfer.events` por cambios significativos. Una consulta inconclusa conserva la orden y no crea eventos adicionales mientras la misma etapa siga pendiente.

| Evento | Condición |
| --- | --- |
| `TransferCreated` | Alta persistida |
| `TransferDebited` | Débito confirmado |
| `TransferCompleted` | Crédito confirmado |
| `TransferRejected` | Cierre por rechazo definitivo, tras devolución si correspondía |
| `TransferPendingVerification` | Entrada en incertidumbre de una etapa |
| `TransferCompensationStarted` | Inicio persistido de la devolución |
| `TransferCompensated` | Devolución confirmada |

**[SPEC]**
Si se devuelve el importe, registrar `TransferCompensated` y después `TransferRejected` en la misma transacción de cierre. El primer evento acredita la devolución y el segundo cierra la orden. Usar una secuencia por orden para distinguir ambos incluso con la misma versión. No hace falta un estado público adicional.

**[NOTE]**
El mensaje local contiene `payload` junto con `eventId`, `orderId`, `sequence`, `type`, `schemaVersion`, `occurredAt`, `source` y `correlationId`. Clave de partición por orden. Restricción única por orden y secuencia, transición protegida por versión y mismo `eventId` en reenvíos. Excluir tokens, datos personales y referencias externas completas.

**[SPEC]**
- Publicar al menos una vez por `transferEvents-out-0`. Marcar `published_at` después del acuse efectivo del broker.
- Ante un fallo, recuperar la reserva y reintentar sin alterar la transferencia. Conservar el identificador del evento incluso si se pierde el acuse.

**[NOTE]**
Auditoría consume `audit.events`, un tópico distinto de `transfer.events`. El contrato compartido y su consumo requieren coordinación.

## 4. Diferencia con el TFM

**[NOTE]**
El apartado 4.2.2 del TFM (documento interno del equipo) contempla revertir el débito ante un crédito desconocido. El artículo anexo mantiene la operación pendiente. Si se perdió la respuesta después de acreditar, una devolución inmediata duplicaría fondos.

**[SPEC]**
Para este incremento se mantiene la orden pendiente hasta verificar el crédito. La revisión del texto académico queda en manos del equipo.

### Recuperación de datos previos y reenvío de solicitudes

**[SPEC]**
- Al repetir una solicitud persistente, buscar primero la clave del titular autenticado. Si coincide la huella del borrador, devolver la orden sin volver a operar, incluso si se desvinculó el destino. Un cambio de contenido genera conflicto. Para una clave nueva se mantienen todas las validaciones previas.
- Al migrar una orden pendiente sin fecha, recuperar la fecha desde `updated_at` solo si la etapa identificada tiene resultado desconocido o es una devolución fallida. Consultar su referencia original. Si falta esa evidencia, mantener la orden pendiente para revisión sin emitir pagos.
- Si la orden antigua carece de eventos, la primera transición observada ocupa la secuencia 1. No reconstruir eventos históricos a partir de suposiciones.

## 5. Historial de cambios

**[NOTE]**
- 0.3.0 · Recuperación de órdenes antiguas y reenvío después de una desvinculación.
- 0.2.0 · Diferencias entre el contrato objetivo y las rutas disponibles. Identidad de las órdenes y mensajes verificados localmente.
- 0.1.0 · Reglas acordadas y propuestas técnicas para revisión.
