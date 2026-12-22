# Integración 4 · Despliegue de Transferencias

**Versión 1.0.0** · InterWallets · Fase 7.3

## AI READING INSTRUCTION

Leé [SPEC] como procedimiento, [NOTE] como contexto y [?] como comprobación pendiente en el servidor.

## 1. Estados de despliegue

**[SPEC]** Usá una etiqueta inmutable del mismo commit para todas las imágenes. Conservá `DEPLOY_COMPOSE_FILES` con los archivos base y de acceso público elegidos. El [script de despliegue](../../../deploy/scripts/deploy.sh) agrega las capas de Transfer según `TRANSFER_MODE` en el archivo privado `deploy/.env` del servidor.

| Modo | Resultado |
| --- | --- |
| `off` o variable ausente | Mantiene el recorrido demo y la imagen original de Keycloak. |
| `prepare` | Instala la imagen con el proveedor OTP. La web continúa en demo. |
| `active` | Activa las cuentas propias, el envío persistente, la verificación, el outbox y Audit. |

**[NOTE]** Un push a la rama de la PR no despliega. La integración en main puede desplegar automáticamente según las variables de GitHub. Incluso en modo demo se ejecutan las migraciones de los servicios al arrancar. El modo de Transfer no revierte esquemas ni reemplaza un realm existente.

## 2. Antes de integrar

**[SPEC]**

1. Identificá la imagen anterior y guardá una copia recuperable de PostgreSQL, del realm y de la configuración privada. Probá la restauración fuera del servidor.
2. Verificá el historial de Flyway frente a main. La PR incorpora Transfer V6–V8, Audit V2 y simuladores A/B V4–V5. Si una instalación de ensayo ya aplicó otra V6, compará el esquema y el checksum. Detené el avance si difieren. No ejecutes repair ni borres volúmenes automáticamente.
3. Verificá que los identificadores nuevos de las semillas y sus movimientos de apertura estén libres antes de aplicar V4. En A son A-0003, A-1001 y A-2001. En B son B10003, B11001 y B12001. Conservá B10001 en USD.
4. Confirmá que el servidor puede descargar la imagen `interwallets-keycloak-otp` de GHCR y dispone de memoria y disco para un broker adicional. El broker privado usa volumen persistente, una réplica y SASL_SSL en una red interna sin publicar puertos. Prepará los [certificados internos](../internal-tls.md) y las [claves de referencias](../reference-protection.md) antes de iniciar la actualización.

## 3. Preparación de la identidad

**[SPEC]** Con autorización para el entorno, desplegá primero `prepare`. Mantené una sesión administrativa de recuperación. Comprobá el proveedor `interwallets-record-otp` antes de cambiar el flujo. El [realm aislado](../../../apps/backend/docker/transfer-realm/realm-interwallets.json) sirve como referencia técnica. No lo importes sobre usuarios existentes ni copies sus contraseñas, UUID o direcciones locales.

1. Configurá en el realm existente los scopes `consent:verify`, `operations:lookup` y `operations:resume` con inclusión en el token. Creá el cliente confidencial `transfer-service` con cuenta de servicio y esos tres permisos más `basic`. Aplicá el mapper de audiencia `interwallets-api`. Deshabilitá los flujos interactivo, implícito y de contraseña. Conservá el secreto solo en Keycloak y Transfer.
2. Conservá el cliente web y sus URL públicas. Verificá los mappers de audiencia y de la nota `otp_verified_at` como entero largo. Restringí `transfers:write` al rol `wallet-user`. Comprobá que el rol lector no reciba ese permiso.
3. Reproducí las configuraciones `iw-1` e `iw-2` y los flujos `iw-login`, `iw-totp`, `iw-steps` e `iw-browser` respetando orden y requisitos. El registro de la hora de OTP va después del formulario OTP. Verificá TOTP de seis dígitos cada 30 segundos, nivel 2 y vigencia de 300 segundos. Activá el flujo de navegador solo después de comprobar el acceso de recuperación.
4. Revisá una exportación administrativa privada con `pwsh -NoProfile -File scripts/transfer/test-realm.ps1 -Path <exportación>`. El control contrasta los campos de la referencia. No verifica el secreto efectivo, el inicio de sesión ni la titularidad. Protegé y eliminá la copia de trabajo según el procedimiento del equipo.
5. Contrastá cada `sub` de Keycloak con las vinculaciones vigentes y el [catálogo sintético](../../../apps/backend/consent-service/src/main/java/com/interwallets/consent/infrastructure/catalog/ProviderCatalog.java). Usá UUID canónicos en minúsculas. Un identificador repetido impide activar el servicio. Los sujetos sin asignación no acceden a cuentas. No cambies identificadores en Keycloak ni reasignes una cartera sin revisar sus consentimientos y órdenes pendientes.

| Variable de Consent | Titular del simulador A | Titular del simulador B | Requisito |
| --- | --- | --- | --- |
| `TRANSFER_PRIMARY_SUBJECT` | customer-1 | customer-2 | Obligatorio |
| `TRANSFER_SECONDARY_SUBJECT` | customer-11 | customer-12 | Opcional |
| `TRANSFER_READER_SUBJECT` | customer-21 | customer-22 | Opcional |

Los permisos dependen del token y de los consentimientos. El mapeo identifica al titular. Comprobá en Keycloak que el lector tenga únicamente el rol de consulta. Dejá en blanco los sujetos opcionales que no existan. Con las tres variables de sujetos en el proceso de validación, repetí el comando del paso 4 con `-CheckSubjects` sobre una exportación privada que incluya los usuarios y roles. Rechaza identificadores repetidos, ausentes del realm, deshabilitados o incompatibles con los roles directos esperados. Revisá aparte los permisos heredados y la titularidad antes de confirmar el realm.

## 4. Activación y comprobaciones

**[SPEC]** Cargá los valores privados en el servidor con acceso restringido. No imprimas la salida expandida de Compose ni copies secretos a GitHub, al historial o a los registros.

- Usá valores independientes de 32 a 128 caracteres alfanuméricos, guion o guion bajo para `TRANSFER_CLIENT_SECRET`, `IW_BROKER_ADMIN`, `IW_BROKER_TRANSFER`, `IW_BROKER_CONSENT`, `IW_BROKER_GATEWAY` e `IW_BROKER_AUDIT`. Usá aleatoriedad criptográfica y sincronizá el primero con Keycloak.
- Antes de activar o actualizar el perfil integrado, configurá la nueva identidad de Consentimientos en el broker y verificá los eventos del realm existente. Seguí la [guía de auditoría](../consent-access-audit.md).
- Generá un único par Ed25519. Usá DER en Base64 de una línea, PKCS#8 para `TRANSFER_GRANT_PRIVATE_KEY` y SPKI para `TRANSFER_GRANT_PUBLIC_KEY`. Solo Transfer recibe la clave privada. Integration recibe la pública. El control previo requiere Bash 4+ y OpenSSL con Ed25519.
- Confirmá `TRANSFER_REALM_VERIFIED=true` solo tras revisar el paso 3. Es una declaración del operador. Establecé `TRANSFER_MODE=active`. No agregues manualmente las capas de pruebas ni cambies `KAFKA_FUNCTIONS` global.
- Tras el despliegue autorizado, verificá la salud de los servicios y el rechazo HTTP 401 de la consulta anónima de cuentas. Revisá el registro por nombre en Eureka, el topic `transfer.events`, el grupo `audit-transfer-v1` y el consumo de Audit. El smoke automático no envía dinero. Reservá las operaciones sintéticas para un entorno aislado.

## 5. Reversión

**[SPEC]** Suspendé primero las nuevas órdenes. Revisá los estados pendientes antes de apagar la verificación. En la base de Transfer, ejecutá consultas de lectura.

```sql
SELECT status, count(*) FROM transfer_order GROUP BY status;
SELECT count(*) FROM outbox_event WHERE published_at IS NULL;
```

Si existen órdenes sin resolver o eventos pendientes, mantené los trabajadores y conciliá con los proveedores y Audit. Un crédito incierto sigue pendiente. Conservá el volumen del broker. Con la operación conciliada, volvé a `prepare` para deshabilitar la integración conservando el proveedor. Restaurá el flujo anterior de Keycloak antes de retirar el proveedor con `off`. Para volver a una imagen anterior, verificá primero la compatibilidad de Flyway y el plan de recuperación de datos. No restaures una copia sobre operaciones nuevas.

## 6. Ensayo local

**[SPEC]** Desde la raíz con Docker, PowerShell 7, Bash, OpenSSL y los [requisitos de Playwright](integration-4-e2e-results.md). Ejecutá en procesos independientes.

```powershell
bash scripts/transfer/test-deploy.sh
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
pwsh -NoProfile -File scripts/transfer/test-upgrade.ps1
pwsh -NoProfile -File scripts/transfer/test-realm.ps1 -Path apps/backend/docker/transfer-realm/realm-interwallets.json
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PackagedOtp
```

**[NOTE]** El ensayo SQL aplica las migraciones ordenadas en transacciones sobre un PostgreSQL desechable. Playwright usa Flyway, la imagen OTP compilada y las capas de Transfer y Kafka sobre la infraestructura local con usuarios sintéticos.

**[?]** Quedan por comprobar en el entorno autorizado la restauración, los sujetos existentes, los permisos de GHCR, el realm real, las claves y el acceso público por Cloudflare.
