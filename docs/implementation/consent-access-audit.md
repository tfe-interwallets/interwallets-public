# Auditoría de consentimientos y accesos
**Version 1.3.0** · InterWallets · 22/12/2026

---

## AI READING INSTRUCTION

Leé `[SPEC]` para implementar y verificar. `[NOTE]` describe decisiones del prototipo y `[?]` indica límites por resolver.

---

## 1. Dónde consultar

**[SPEC]**
| Operación | Destino | Contenido y límites |
|---|---|---|
| Inicio y cierre de sesión, incluido el error | Eventos del realm en Keycloak | `LOGIN`, `LOGIN_ERROR`, `LOGOUT`, `LOGOUT_ERROR`. El sujeto puede faltar cuando no se logra identificar al usuario. |
| Bloqueo temporal (T-01) | Eventos del realm en Keycloak | `USER_DISABLED_BY_TEMPORARY_LOCKOUT` acredita la activación del bloqueo. Relacionar por sujeto y hora con los errores previos, el rechazo durante el bloqueo y el siguiente `LOGIN`. |
| Rechazo 401 o 403 que pasa por el gateway | Logger `interwallets.audit.access` y copia en `gateway.access` en modo activo | Instante UTC, sujeto UUID verificado o `unknown`, método, área de la API, estado HTTP e identificador de petición. No se copia el cuerpo, la ruta completa, los parámetros ni las cabeceras. |
| Alta, cambio de alcance, renovación, revocación y detección del vencimiento | `consent_audit_event` en la base de consentimientos | El cambio y su evento se confirman juntos. El vencimiento se registra al detectarse. El sujeto identifica al titular del vínculo. |
| Copia de consentimientos en modo integrado | `audit_event` en la base de auditoría | Buscar por `actor_sub`, `id` o `resource_ref`. El rol `audit_app` puede consultar e insertar. |
| Transferencias | `audit_event` con `event_sequence` y orden asociada | El tópico `transfer.events` conserva el contrato anterior. El sujeto se comprueba en la orden con su correlación. |

**[NOTE]**
El registro de contenedores del gateway tiene rotación. Su ventana depende del volumen de tráfico. Para el laboratorio se eligieron 30 días de retención en Keycloak, ajustables a la política acordada. Los registros de PostgreSQL de consentimientos y auditoría se conservan hasta una actuación administrativa. Restringir la lectura a operadores autorizados.

## 2. Contrato y entrega

**[SPEC]**
- La migración V3 de Consentimientos crea un historial de inserción y una tabla separada de acuses. Un disparador impide actualizar, eliminar o truncar el historial por DML normal. El propietario de la base conserva privilegios administrativos.
- Tras confirmar la transacción se emite `consent_audit`. Si hay reversión no queda ni mensaje de éxito ni fila publicable. Cuando Kafka no está habilitado, el registro local sigue disponible.
- `APP_CONSENT_AUDIT_PUBLISH=true` activa la entrega de pendientes. El publicador selecciona un evento con bloqueo de fila, espera el acuse del broker y guarda el recibo. Si la entrega falla se reintenta. El recibo del broker no demuestra por sí solo la persistencia en Auditoría.
- El tópico privado `audit.events` recibe JSON con `eventId`, `occurredAt`, `traceId`, `actorSub`, `action`, `resourceRef` y `outcome`. La clave es la referencia interna `link:<UUID>`. `action` sigue el formato `consent.<operación>.<proveedor>.<alcance>`. El alcance es `-` cuando no corresponde.
- `traceId` coincide con el identificador del evento en esta versión. No representa una traza HTTP distribuida. El consumidor usa `eventId` como clave primaria para tolerar reenvíos. El formato anterior de #50 con `userId` sin `eventId` sigue admitido, sin deduplicación garantizada.
- El cambio conserva el enmascaramiento de referencias de #50. No se incluyen números de cuenta, saldos ni credenciales en el mensaje de consentimiento.

## 3. Activación y actualización

**[SPEC]**
1. En instalaciones nuevas, las dos plantillas del realm habilitan los cuatro tipos de eventos. Para un realm ya existente, habilitar el almacenamiento de eventos de usuario, seleccionar esos tipos y definir la retención. No reemplazar el realm ni eliminar sus usuarios. Verificar una exportación privada con `scripts/transfer/test-realm.ps1` para el perfil de transferencias.
2. Antes de actualizar un despliegue activo, provisionar `IW_BROKER_CONSENT` e `IW_BROKER_GATEWAY` en el entorno privado. Usar una credencial aleatoria distinta por servicio de 32 a 128 caracteres alfanuméricos, guion o guion bajo. Nunca versionar su valor.
3. Aplicar conjuntamente los archivos Compose del perfil activo. El broker debe cargar el nuevo usuario y `kafka-init` debe crear el tópico y sus permisos. Consentimientos escribe en `audit.events`. Auditoría lee con grupo `audit-service`. Transferencias mantiene su propio usuario.
4. Activar `APP_AUDIT_EVENTS_ENABLED=true` junto con `KAFKA_FUNCTIONS=transferEvents;auditEvents` en Auditoría. Compose integrado ya incluye estos valores. Verificar que los pendientes históricos sean aptos para exportación antes de activar el publicador en una base existente.
5. Verificar desde la raíz con datos sintéticos y Docker. La última orden crea y retira un proyecto temporal.

```powershell
.\gradlew.bat :backend:consent-service:test :backend:audit-service:test :backend:api-gateway:test
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
pwsh -NoProfile -File scripts/transfer/test-upgrade.ps1
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence
```

**[NOTE]**
Comprobar los pendientes en Consentimientos y el total recibido en Auditoría por separado. Para una conciliación exacta, el verificador compara los identificadores, actores, acciones, vínculos y resultados en el laboratorio.

```sql
-- Consentimientos
SELECT count(*) AS pendientes
FROM consent_audit_event e
WHERE NOT EXISTS (SELECT 1 FROM consent_audit_delivery d WHERE d.event_id = e.id);

-- Auditoría
SELECT action, outcome, count(*) FROM audit_event
WHERE action LIKE 'consent.%' GROUP BY action, outcome;
```

**[?]**
Quedan fuera de esta verificación la retención definitiva, la configuración efectiva de producción, la caída prolongada del broker y el cifrado de los canales internos. El registro de rechazos cubre el gateway. Las solicitudes detenidas antes de alcanzarlo o realizadas directamente a servicios internos requieren evidencia en su origen.

## 4. Archivo de rechazos del gateway

**[SPEC]**
- En modo activo, `APP_GATEWAY_AUDIT_ARCHIVE=true` copia cada rechazo registrado al tópico privado `gateway.access`. El usuario `gateway` tiene escritura y consulta de metadatos. El usuario `audit` tiene lectura y consulta de metadatos con el grupo `audit-gateway-v1`. Ninguno recibe permisos de eliminación. El administrador mantiene control del broker.
- `kafka-init` aplica `ACCESS_RETENTION_MS` al crear o actualizar el tópico. El valor predeterminado de 2.592.000.000 ms equivale a 30 días desde la recepción en Kafka. La eliminación opera por segmentos, configurados con una hora de rotación. Puede haber demoras. Reducir el plazo puede eliminar registros existentes.
- Restringir el acceso a Docker, al volumen y a los secretos del broker. La rotación por tamaño del registro local tiene una ventana independiente. Restringir también los permisos de consulta de eventos en Keycloak.
- Para verificar la caducidad, ejecutar `pwsh -NoProfile -File scripts/transfer/test-gateway-retention.ps1`. Usa dos mensajes sintéticos, un broker sin red externa y una ventana de 15 segundos.

**[NOTE]**
La copia es asíncrona. Si Kafka falla o se satura la cola de 1024 entradas, puede perderse la copia y quedar solo el registro local. Revisar las advertencias del publicador. El tópico tiene una réplica. El control de permisos no garantiza inmutabilidad frente al administrador. El broker usa SASL_SSL con [certificados internos](internal-tls.md).

## 5. Bloqueo temporal

**[SPEC]**
En instalaciones existentes, comprobar los eventos guardados y la política efectiva antes de la entrega. Añadir `USER_DISABLED_BY_TEMPORARY_LOCKOUT` sin retirar los demás eventos habilitados. Validar la exportación del perfil integrado con [test-realm.ps1](../../scripts/transfer/test-realm.ps1). Mantener fuera del repositorio las exportaciones y los registros individuales.

**[NOTE]**
Las dos plantillas establecen un factor de cinco fallos, un primer incremento de 60 segundos y un máximo de 900 segundos. Keycloak también contempla un bloqueo por fallos muy próximos entre sí. La prueba del umbral distingue ambas reglas. Consultar la [guía de administración de Keycloak](https://www.keycloak.org/docs/latest/server_admin/index.html#_brute_force_attacks).

## 6. Decisiones de autorización del broker privado

**[SPEC]**
Kafka registra los rechazos en `/var/lib/kafka/data/authorization.log` del volumen `transfer-events-data`. El autorizador usa permisos 0600, un archivo activo y un máximo de cinco archivos rotados de 10 MB nominales cada uno. La conservación depende del volumen y la frecuencia de escritura. El plazo de 30 días del tópico gateway.access es independiente.

**[NOTE]**
La extensión de Log4j requiere Docker Compose compatible con `configs.content`. Restringí el acceso operativo al volumen porque el registro contiene identidades técnicas y direcciones internas. El cambio se aplica a las decisiones nuevas. Antes de reemplazar un broker existente, conservá bajo acceso restringido los archivos anteriores de `/opt/kafka/logs/kafka-authorizer.log*` que deban mantenerse. Ver la [prueba de autorizaciones](../results/oe4/2026-12-22/kafka-authorization.md).

## 7. Historial de cambios

**[NOTE]**
- 1.3.0 · Registro persistente de autorizaciones del broker privado.
- 1.2.0 · Registro específico y comprobación de la política de bloqueo temporal.
- 1.1.0 · Archivo de rechazos, permisos y verificación de caducidad.
- 1.0.0 · Entrega transaccional de consentimientos, eventos de Keycloak y registro de rechazos del gateway.
