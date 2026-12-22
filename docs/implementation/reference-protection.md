# Protección de referencias de proveedor
**Version 1.1.0** · InterWallets · 22/12/2026

---

## AI READING INSTRUCTION

Leé `[SPEC]` para operar los servicios. `[NOTE]` explica las decisiones y `[?]` delimita la evidencia.

---

## 1. Aprovisionamiento y actualización

**[SPEC]**
1. Detené las escrituras y las instancias anteriores de Consentimientos y Transferencias antes de migrar. Verificá una copia recuperable de cada base y protegé su acceso. Las versiones anteriores necesitan las columnas retiradas.
2. Generá una vez tres valores independientes de 32 bytes aleatorios en hexadecimal. Usá `openssl rand -hex 32` por separado para cada valor, en una terminal privada. En instalaciones nuevas de despliegue, `deploy/scripts/generate-env.sh` completa las tres variables. En instalaciones existentes agregalas al archivo privado sin regenerar los demás secretos. Aplican también al modo de demostración.
3. Entregá `CONSENT_REFERENCE_KEY` solo a Consentimientos, `QUERY_MOVEMENT_KEY` solo a Consultas y `TRANSFER_REFERENCE_KEY` solo a Transferencias. El laboratorio de resiliencia necesita las claves de Consentimientos y Consultas. Para desarrollo con Compose usá el archivo local ignorado por Git. Con Gradle directo proporcioná la variable al proceso correspondiente. Mantené una copia de recuperación de cada clave separada de la base. Nunca incluyas los valores en el TFM, archivos compartidos o registros.
4. Arrancá los servicios nuevos con las claves estables. Flyway ejecuta las migraciones Java dentro de una transacción por base. Reservá una ventana para los bloqueos de esquema y el procesamiento de filas. Comprobá V4 en Consentimientos y V9 en Transferencias, la lectura de cuentas, una operación y su reintento.
5. Si la comprobación de clave falla en el arranque, recuperá la clave correspondiente. Cambiar el valor del entorno sin migrar los datos impide el arranque. Para volver al esquema anterior, restaurá las copias coherentes con los servicios detenidos antes de reabrir escrituras. No borres bases ni modifiques el historial de Flyway para eludir el control.

**[NOTE]**
Los pasos de migración y restauración de bases corresponden a Consentimientos y Transferencias. Para T-05, Consultas solo necesita recibir `QUERY_MOVEMENT_KEY` en todas sus instancias con lecturas reales. No modifica los movimientos almacenados. Al actualizar, los identificadores de la interfaz cambian una vez y deben renovarse las referencias guardadas por los consumidores. Una rotación posterior de esta clave también cambia los identificadores públicos. Mantener el mismo valor entre réplicas y reinicios.

## 2. Datos y controles

**[SPEC]**
| Servicio | Cambio | Conservación |
|---|---|---|
| Consultas | [MovementIds](../../apps/backend/query-service/src/main/java/com/interwallets/query/application/MovementIds.java) calcula un identificador opaco con HMAC-SHA-256 de proveedor, vínculo y movimiento. Cada campo lleva su longitud en bytes. | El contrato mantiene una cadena y el vínculo local. La respuesta sigue sin necesitar el número de cuenta externo. |
| Consentimientos | [V4](../../apps/backend/consent-service/src/main/java/com/interwallets/consent/infrastructure/V4__protect_references.java) sustituye `external_account_id` por AES-256-GCM con nonce aleatorio de 96 bits y etiqueta de 128 bits. La autenticación vincula el dato a la fila y al vínculo. Un índice HMAC-SHA-256 por vínculo mantiene la unicidad con una clave derivada distinta. | Se preservan los UUID, la moneda y la máscara pública. El servicio autorizado recupera la referencia para validación y operaciones internas. |
| Transferencias | [V9](../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/V9__protect_references.java) convierte referencias pendientes en huellas HMAC-SHA-256 separadas por intención y por extremo. Retira las columnas originales. | Al consumir se eliminan ambas huellas en la misma transacción. Se conservan los metadatos necesarios para reintentos. Cada minuto se eliminan las intenciones vencidas sin consumir. La validación sigue aplicando el vencimiento de cinco minutos aunque el proceso de limpieza aún no haya corrido. |

**[NOTE]**
Cada base guarda un marcador de comprobación derivado de la clave de su servicio. La aplicación lo valida antes de aceptar tráfico. El control de despliegue rechaza claves ausentes, mal formadas o iguales. El aislamiento de roles SQL sigue siendo necesario. Quien administra Docker o el host puede acceder al entorno de los procesos.

## 3. Verificación

**[SPEC]**
Usá bases desechables y Docker desde la raíz del repositorio.

```powershell
.\gradlew.bat :backend:common-security:test :backend:consent-service:test :backend:transfer-service:test :backend:api-gateway:test :backend:audit-service:test
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence
```

Los casos `ReferenceMigrationTests` ejecutan Flyway sobre datos anteriores. El ensayo SQL de `test-upgrade.ps1` por sí solo no ejecuta migraciones Java. El recorrido integrado utiliza claves efímeras, compara los lectores SQL y busca identificadores sintéticos en cuentas, intenciones, órdenes, mensajes, auditoría y registros. Ver el [informe de OE4](../results/oe4/2026-12-21/README.md).

**[?]**
La migración protege el contenido lógico actual. Las copias previas, registros WAL y páginas antiguas pueden contener datos anteriores. Aplicá cifrado de soporte, acceso restringido y caducidad de copias según el entorno. Quedan fuera la rotación automática de claves, el almacenamiento de tokens reales de proveedor y el cifrado de las comunicaciones de RNF-04. El catálogo y los simuladores siguen incluyendo identificadores sintéticos de prueba.

## 4. Historial de cambios

**[NOTE]**
- 1.1.0 · Clave independiente para los identificadores públicos de movimientos.
- 1.0.0 · Protección de referencias persistidas y minimización de intenciones.
