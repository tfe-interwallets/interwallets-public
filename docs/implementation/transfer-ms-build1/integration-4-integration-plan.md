# Integración 4 · Transferencias entre cuentas propias — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ejecutar y recuperar transferencias simuladas entre cuentas propias con evidencia en los proveedores, Transfer y Auditoría.

**Architecture:** Transfer orquesta mediante Consent e Integration. Query entrega saldos y movimientos y Audit consume el outbox por Kafka. La web entra por el BFF y el gateway.

**Tech Stack:** JDK 25, Spring Boot 4.0.10, Gradle Wrapper, PostgreSQL 17, Flyway, Kafka 4.0.0, Testcontainers, Keycloak 26.8.2, Next.js, Auth.js, pnpm 10.33.3, Vitest y Playwright.

**Spec:** [Diseño 0.2.0](integration-4-integration-design.md) · `docs/implementation/transfer-ms-build1/integration-4-integration-design.md`

**Version 0.1.0** · InterWallets · 2026-12-14 · Propuesta de ejecución desde `6fdcb64`

## AI READING INSTRUCTION

Leé `[SPEC]` para restricciones y tareas. `[NOTE]` identifica antecedentes y `[?]` decisiones técnicas propuestas. Las casillas indican trabajo futuro. Este plan continúa las [fases 0 a 6](integration-4-full-plan.md).

## Global Constraints

**[SPEC]**
- Ejecutar en orden desde la raíz en una rama aislada. Confirmar el alcance autorizado por el equipo antes de editar módulos ajenos. Sin push, despliegue ni datos reales.
- Usar pruebas con Docker activo y cero omisiones. Ejecutar Gradle y Nx en serie. En tareas con dos simuladores, ejecutar los casos comunes en ambas suites y los específicos en su simulador. Los ejemplos son aserciones de contrato, con adaptadores de prueba locales a cada suite. El primer fallo debe ser por la capacidad ausente, nunca por infraestructura.
- Conservar la demo por defecto hasta validar la integración. Activar el perfil integrado únicamente en el entorno aislado. No modificar migraciones aplicadas ni reiniciar volúmenes compartidos.
- Solo cuentas propias distintas, importe positivo en centavos, misma moneda ARS, USD o EUR, sin conversión ni comisión. Misma billetera permitida. C queda fuera de las escrituras.
- Vínculos READ por defecto, TRANSFER explícito. Confirmación de cada orden y segundo factor reciente durante 300 segundos configurables. Sin secretos en Git, eventos o evidencias.
- No repetir escrituras inciertas. Reconsultar por referencia mientras esté autorizado. Ningún saldo desconocido se representa como cero.

## Review Focus

**[SPEC]**
1. Una clave repetida tras recargar o caducar la intención recupera la misma orden (tareas 7 y 12).
2. Una respuesta perdida tras el crédito y un reinicio no causan una devolución (tareas 4 y 8).
3. Una revocación entre débito y crédito exige reconfirmar antes de iniciar el crédito (tareas 8 y 9).
4. Refrescar un token no renueva el segundo factor (tareas 1 y 11).
5. Una lectura parcial o un evento tardío no revierte el estado ni duplica efectos (tareas 10 y 13).

---

## 1. Estructura y dependencias

**[SPEC]**
| Fase | Tareas | Responsabilidad y salida comprobable |
| --- | --- | --- |
| 7 | 1–3 | Identidad, cuentas y consentimiento por titular |
| 8 | 4–5 | Operaciones locales y contrato uniforme de Integration |
| 9 | 6–9 | Adaptadores, intención, recuperación y API persistente |
| 10 | 10–13 | Auditoría, autenticación web, envío y consultas |
| 11 | 14 | Ensayo integral y evidencia del TFM |

**[NOTE]**
El contrato de cada tarea viaja en su bloque Interfaces. Los nombres de métodos de prueba identifican los casos que debe implementar cada suite. Las rutas de archivo en los comandos de Git se limitan al conjunto de la tarea. Revisar el diff de cada ruta antes del commit. Para los archivos que solo se crean condicionalmente, incluir únicamente las rutas realmente implementadas.

**[?]**
El módulo local `keycloak-otp` para registrar la hora del segundo factor y los permisos firmados por etapa son propuestas de implementación. Verificar primero si el realm ya proporciona evidencia equivalente antes de añadir una extensión. Las rutas nuevas, nombres de permisos, duración de intención de 300 segundos independiente del TOTP, sondeo de 15 segundos y alerta tras 30 minutos son propuestas configurables del plan. No son umbrales del TFM.


### Task 1: Identidad y vigencia del segundo factor

**Files:**
- Modify: `apps/backend/docker/keycloak/realm-interwallets.json`
- Modify: `apps/backend/docker-compose.yml`
- Modify: `compose.yml`
- Create: `apps/backend/consent-service/src/main/java/com/interwallets/consent/security/StrongAuthentication.java`
- Modify: `apps/backend/consent-service/src/main/java/com/interwallets/consent/api/provider/ConsentProviderController.java`
- Modify: `settings.gradle.kts`
- Create: `apps/backend/keycloak-otp/build.gradle.kts`
- Create: `apps/backend/keycloak-otp/src/main/java/com/interwallets/otp/OtpTimeAuthenticator.java`
- Create: `apps/backend/keycloak-otp/src/main/java/com/interwallets/otp/OtpTimeFactory.java`
- Create: `apps/backend/keycloak-otp/src/main/resources/META-INF/services/org.keycloak.authentication.AuthenticatorFactory`
- Test: `apps/backend/consent-service/src/test/java/com/interwallets/consent/StrongAuthenticationTests.java`

**Interfaces:**
- Consumes: JWT de Keycloak y rol wallet-user
- Produces: StrongAuthentication.requireRecent(Jwt jwt, Instant now) → void. Nivel acr=2 y evidencia firmada otp_verified_at en segundos de época, edad 0..299. Cliente transfer-service con permisos consent:verify, operations:lookup, operations:resume, sin alta de órdenes.

- [ ] **Step 1: Escribir `rejectsStaleFactorAfterRefresh`** Probar además ausencia, fecha futura, rol de consulta y cliente técnico intentando vincular.

```java
assertThat(statusAt(299)).isEqualTo(201);
assertThat(statusAt(300)).isEqualTo(403);
assertThat(refreshedWithoutOtp(301)).isEqualTo(403);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:consent-service:test --tests "*.StrongAuthenticationTests"`
Expected: FAIL en `rejectsStaleFactorAfterRefresh` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Configurar flujo escalonado, inscripción requerida y política TOTP. Emitir la marca solo tras OTP correcto y conservarla al renovar. Si hace falta un autenticador SPI, incluir su compilación reproducible y carga local. Configurar los tres usuarios de prueba y separar permisos por rol.
- [ ] **Step 4: Integrar y proteger los límites** Aplicar la validación al alta, renovación y ampliación. Verificar con el realm importado en una instancia desechable que un refresh conserva la fecha. Denegar si falta evidencia. Verificar la compilación del SPI, cuando corresponda, con `./gradlew.bat :backend:keycloak-otp:build` (Expected: BUILD SUCCESSFUL).

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:consent-service:test`
Expected: BUILD SUCCESSFUL con `rejectsStaleFactorAfterRefresh` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/docker/keycloak/realm-interwallets.json', 'apps/backend/docker-compose.yml', 'compose.yml', 'apps/backend/consent-service/src/main/java/com/interwallets/consent/security/StrongAuthentication.java', 'apps/backend/consent-service/src/main/java/com/interwallets/consent/api/provider/ConsentProviderController.java', 'settings.gradle.kts', 'apps/backend/keycloak-otp/build.gradle.kts', 'apps/backend/keycloak-otp/src/main/java/com/interwallets/otp/OtpTimeAuthenticator.java', 'apps/backend/keycloak-otp/src/main/java/com/interwallets/otp/OtpTimeFactory.java', 'apps/backend/keycloak-otp/src/main/resources/META-INF/services/org.keycloak.authentication.AuthenticatorFactory', 'apps/backend/consent-service/src/test/java/com/interwallets/consent/StrongAuthenticationTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(auth): configura autenticación reforzada y cliente técnico" -- $files
```
Expected: commit local de auth sin cambios de otras tareas.

### Task 2: Cuentas sintéticas independientes

**Files:**
- Create: `apps/backend/simulators/sim-a/src/main/resources/db/migration/V4__transfer_accounts.sql`
- Create: `apps/backend/simulators/sim-a/src/main/resources/db/sim-reset.sql`
- Test: `apps/backend/simulators/sim-a/src/test/java/com/interwallets/sima/AccountSeedTests.java`
- Create: `apps/backend/simulators/sim-b/src/main/resources/db/migration/V4__transfer_accounts.sql`
- Create: `apps/backend/simulators/sim-b/src/main/resources/db/sim-reset.sql`
- Test: `apps/backend/simulators/sim-b/src/test/java/com/interwallets/simb/AccountSeedTests.java`

**Interfaces:**
- Consumes: Semillas V2 y fechas relativas V3
- Produces: A-0003 y B10003 con ARS 25000,00 cada una. A-0001 y A-0002 conservan ARS y USD, B10001 y B10002 conservan USD y EUR.

- [ ] **Step 1: Escribir `retainsOriginalCurrenciesOnReset`** En A comprobar A-0003 y las dos monedas originales. En ambos probar dos reinicios de datos y ausencia de cuentas compartidas.

```java
Para A usar assertThat(amount("A-0003")).isEqualByComparingTo("25000.00") y verificar ARS y USD originales. En ambos probar reset doble y aislamiento. Asociar customer-1 en A y customer-2 en B al titular principal.
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:simulators:sim-a:test --tests "*.AccountSeedTests" :backend:simulators:sim-b:test --tests "*.AccountSeedTests"`
Expected: FAIL en `retainsOriginalCurrenciesOnReset` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Agregar V4 y reproducir en sim-reset el mismo catálogo con saldo y movimiento inicial coherentes. Conservar los dueños originales por proveedor para el operador principal.
- [ ] **Step 4: Integrar y proteger los límites** Asignar A-1001/B11001 al segundo operador y A-2001/B12001 al lector, ARS 1000,00 cada cuenta. Mantener dueños externos disjuntos y acordar el mapeo con Consent.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:simulators:sim-a:test :backend:simulators:sim-b:test`
Expected: BUILD SUCCESSFUL con `retainsOriginalCurrenciesOnReset` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/simulators/sim-a/src/main/resources/db/migration/V4__transfer_accounts.sql', 'apps/backend/simulators/sim-a/src/main/resources/db/sim-reset.sql', 'apps/backend/simulators/sim-a/src/test/java/com/interwallets/sima/AccountSeedTests.java', 'apps/backend/simulators/sim-b/src/main/resources/db/migration/V4__transfer_accounts.sql', 'apps/backend/simulators/sim-b/src/main/resources/db/sim-reset.sql', 'apps/backend/simulators/sim-b/src/test/java/com/interwallets/simb/AccountSeedTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(simulators): amplía los datos sintéticos por titular" -- $files
```
Expected: commit local de simulators sin cambios de otras tareas.

### Task 3: Vinculación y permisos por cuenta

**Files:**
- Modify: `apps/backend/consent-service/src/main/java/com/interwallets/consent/application/ProviderLinkService.java`
- Modify: `apps/backend/consent-service/src/main/java/com/interwallets/consent/infrastructure/catalog/ProviderCatalog.java`
- Modify: `apps/backend/consent-service/src/main/java/com/interwallets/consent/infrastructure/catalog/CatalogProviderAccountsAdapter.java`
- Modify: `apps/backend/consent-service/src/main/java/com/interwallets/consent/api/internal/InternalConsentController.java`
- Create: `apps/backend/consent-service/src/main/java/com/interwallets/consent/application/TransferAuthorization.java`
- Test: `apps/backend/consent-service/src/test/java/com/interwallets/consent/TransferConsentTests.java`

**Interfaces:**
- Consumes: Sujetos del realm, catálogo de la tarea 2 y StrongAuthentication.requireRecent(Jwt, Instant)
- Produces: GET /internal/consent/accounts?scope=TRANSFER → InternalAccountView[]. POST /internal/consent/verify con {subject,linkedAccountId,orderId} → {active,providerCode,externalAccountId,currency} restringido al cliente técnico.

- [ ] **Step 1: Escribir `syncsWithoutGrantingTransferByDefault`** Verificar renovación, expiración, revocación, usuario sin mapeo y dos ampliaciones concurrentes sin cambiar UUID.

```java
assertThat(readOnlyTransferAccounts()).isEmpty();
assertThat(linkTwice("TRANSFER")).doesNotHaveDuplicates();
assertThat(otherOwnerStatus()).isEqualTo(403);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:consent-service:test --tests "*.TransferConsentTests"`
Expected: FAIL en `syncsWithoutGrantingTransferByDefault` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Filtrar por sujeto estable y proveedor. Reconciliar por vínculo y cuenta externa bajo bloqueo al confirmar o ampliar. Impedir que un lector se conceda TRANSFER.
- [ ] **Step 4: Integrar y proteger los límites** Implementar TransferAuthorization.verify(String subject, UUID linkedAccountId, UUID orderId) → decisión de vigencia. Validar emisor, audiencia, cliente y permiso. Negar por defecto y mantener /internal fuera del gateway.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:consent-service:test`
Expected: BUILD SUCCESSFUL con `syncsWithoutGrantingTransferByDefault` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/consent-service/src/main/java/com/interwallets/consent/application/ProviderLinkService.java', 'apps/backend/consent-service/src/main/java/com/interwallets/consent/infrastructure/catalog/ProviderCatalog.java', 'apps/backend/consent-service/src/main/java/com/interwallets/consent/infrastructure/catalog/CatalogProviderAccountsAdapter.java', 'apps/backend/consent-service/src/main/java/com/interwallets/consent/api/internal/InternalConsentController.java', 'apps/backend/consent-service/src/main/java/com/interwallets/consent/application/TransferAuthorization.java', 'apps/backend/consent-service/src/test/java/com/interwallets/consent/TransferConsentTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(consent): aísla cuentas y valida permisos por proveedor" -- $files
```
Expected: commit local de consent sin cambios de otras tareas.

### Task 4: Operaciones atómicas de A y B

**Files:**
- Create: `apps/backend/simulators/sim-a/src/main/resources/db/migration/V5__operation_receipts.sql`
- Create: `apps/backend/simulators/sim-a/src/main/resources/db/sim-reset.sql`
- Create: `apps/backend/simulators/sim-a/src/main/java/com/interwallets/sima/application/OperationLedger.java`
- Modify: `apps/backend/simulators/sim-a/src/main/java/com/interwallets/sima/api/SimAAccountController.java`
- Test: `apps/backend/simulators/sim-a/src/test/java/com/interwallets/sima/OperationLedgerTests.java`
- Create: `apps/backend/simulators/sim-b/src/main/resources/db/migration/V5__operation_receipts.sql`
- Create: `apps/backend/simulators/sim-b/src/main/resources/db/sim-reset.sql`
- Create: `apps/backend/simulators/sim-b/src/main/java/com/interwallets/simb/application/OperationLedger.java`
- Modify: `apps/backend/simulators/sim-b/src/main/java/com/interwallets/simb/api/SimBWalletController.java`
- Test: `apps/backend/simulators/sim-b/src/test/java/com/interwallets/simb/OperationLedgerTests.java`

**Interfaces:**
- Consumes: Cuentas V4. A usa /accounts/{id} e importe decimal, B /v1/wallets/{id} y unidades menores.
- Produces: POST debit, credit, refund y GET operations/{reference} relativos a la cuenta. OperationLedger.apply(UUID reference, String kind, String account, long cents, String currency, UUID originalDebit) → Receipt. Estados CONFIRMED, FAILED, UNKNOWN.

- [ ] **Step 1: Escribir `deduplicatesLostReplies`** Competir con dos débitos de 300 sobre 480. Probar cambio de importe con igual referencia, cuenta ajena, moneda incorrecta, caída al insertar movimiento y segunda devolución con otra clave.

```java
assertThat(replay().receipt()).isEqualTo(firstReceipt());
assertThat(movementsForReference()).isOne();
assertThat(refundTwiceCount()).isOne();
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:simulators:sim-a:test --tests "*.OperationLedgerTests" :backend:simulators:sim-b:test --tests "*.OperationLedgerTests"`
Expected: FAIL en `deduplicatesLostReplies` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** En una transacción reclamar referencia única, contrastar huella, validar titular, moneda e importe y actualizar saldo con condición de fondos. Insertar movimiento y resultado juntos. Persistir rechazos definitivos y revertir fallos técnicos.
- [ ] **Step 4: Integrar y proteger los límites** Vincular refund al débito confirmado de igual cuenta, moneda e importe con restricción única. Conservar formatos nativos y devolver el comprobante original en repetición idéntica, 409 en conflicto. La ausencia de registro equivale a UNKNOWN. Evitar que un error de transporte se clasifique como rechazo. Limpiar recibos solo en reset de prueba.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:simulators:sim-a:test :backend:simulators:sim-b:test`
Expected: BUILD SUCCESSFUL con `deduplicatesLostReplies` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/simulators/sim-a/src/main/resources/db/migration/V5__operation_receipts.sql', 'apps/backend/simulators/sim-a/src/main/resources/db/sim-reset.sql', 'apps/backend/simulators/sim-a/src/main/java/com/interwallets/sima/application/OperationLedger.java', 'apps/backend/simulators/sim-a/src/main/java/com/interwallets/sima/api/SimAAccountController.java', 'apps/backend/simulators/sim-a/src/test/java/com/interwallets/sima/OperationLedgerTests.java', 'apps/backend/simulators/sim-b/src/main/resources/db/migration/V5__operation_receipts.sql', 'apps/backend/simulators/sim-b/src/main/resources/db/sim-reset.sql', 'apps/backend/simulators/sim-b/src/main/java/com/interwallets/simb/application/OperationLedger.java', 'apps/backend/simulators/sim-b/src/main/java/com/interwallets/simb/api/SimBWalletController.java', 'apps/backend/simulators/sim-b/src/test/java/com/interwallets/simb/OperationLedgerTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(simulators): registra operaciones idempotentes y devoluciones" -- $files
```
Expected: commit local de simulators sin cambios de otras tareas.

### Task 5: Normalización de operaciones en Integration

**Files:**
- Modify: `apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/ProviderAdapter.java`
- Modify: `apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/SimAProviderAdapter.java`
- Modify: `apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/SimBProviderAdapter.java`
- Modify: `apps/backend/integration-service/src/main/java/com/interwallets/integration/infrastructure/adapter/ResilientProviderAdapter.java`
- Create: `apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/ProviderOperation.java`
- Create: `apps/backend/integration-service/src/main/java/com/interwallets/integration/api/internal/ProviderOperationsController.java`
- Create: `apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/OperationOutcome.java`
- Create: `apps/backend/integration-service/src/main/java/com/interwallets/integration/application/OperationGrantVerifier.java`
- Test: `apps/backend/integration-service/src/test/java/com/interwallets/integration/ProviderOperationsTests.java`

**Interfaces:**
- Consumes: Contratos de A y B de tarea 4, UUID estable por operación y correlación de orden
- Produces: POST /internal/integration/providers/{providerCode}/accounts/{accountId}/operations con {reference,kind,cents,currency,originalDebit,orderId} y GET en la misma ruta con /{reference}. Respuesta {status,receipt,rejection}.

- [ ] **Step 1: Escribir `normalizesWithoutRetryingWrites`** Probar 404 de consulta, 5xx y respuesta incompleta como UNKNOWN, rechazo concluyente como FAILED y cuenta sin capacidad sin envío.

```java
assertThat(amountA(10000)).isEqualByComparingTo("100.00");
assertThat(amountB(10000)).isEqualTo(10000L);
assertThat(writesOnTimeout()).isOne();
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:integration-service:test --tests "*.ProviderOperationsTests"`
Expected: FAIL en `normalizesWithoutRetryingWrites` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Añadir ProviderAdapter.execute(ProviderOperation operation) y lookup(String accountId, UUID reference) con resultado normalizado de tres estados y métodos por defecto de capacidad no admitida para C. Conservar interfaces existentes y delegar en una única implementación por proveedor. Validar firma, audiencia, expiración y coincidencia de campos del permiso de etapa definido en tarea 6, con clave pública de entorno y fixture firmado de prueba.
- [ ] **Step 4: Integrar y proteger los límites** Validar permisos según lectura o ejecución y propagar la correlación. Autorizar ejecución inicial mediante token de usuario reforzado. Para recuperación exigir identidad de servicio y autorización acotada a la orden y etapa previamente registradas. Aplicar resiliencia con reintentos solo a lecturas.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:integration-service:test`
Expected: BUILD SUCCESSFUL con `normalizesWithoutRetryingWrites` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/ProviderAdapter.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/SimAProviderAdapter.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/SimBProviderAdapter.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/infrastructure/adapter/ResilientProviderAdapter.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/ProviderOperation.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/api/internal/ProviderOperationsController.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/domain/port/OperationOutcome.java', 'apps/backend/integration-service/src/main/java/com/interwallets/integration/application/OperationGrantVerifier.java', 'apps/backend/integration-service/src/test/java/com/interwallets/integration/ProviderOperationsTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(integration): normaliza escrituras y consulta por referencia" -- $files
```
Expected: commit local de integration sin cambios de otras tareas.

### Task 6: Adaptadores de Transfer y contexto de recuperación

**Files:**
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/port/TransferProvider.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/ConsentAccounts.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/IntegrationProvider.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/ServiceIdentity.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/config/RecoveryConfiguration.java`
- Modify: `apps/backend/transfer-service/src/main/resources/application.yml`
- Modify: `apps/backend/transfer-service/build.gradle.kts`
- Modify: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/WalletSimulator.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/OperationContext.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/OperationGrantIssuer.java`
- Test: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/TransferAdapterTests.java`

**Interfaces:**
- Consumes: Contratos internos de tareas 3 y 5. TransferAccounts.authorizedAccount(String subject, UUID linkedAccountId) → Optional<Account>.
- Produces: IntegrationProvider.execute(Operation operation) → ProviderResult y lookup(Operation operation) → ProviderResult. Extender Operation con UUID orderId y UUID originalDebit opcional. ServiceIdentity.token() → String solo en memoria.

- [ ] **Step 1: Escribir `routesByOriginalReference`** Verificar que se consulta el proveedor original y se rechaza una cuenta revinculada a otro titular. Simular credenciales caducadas y conexión perdida. Usar OperationContext(UUID orderId, String subject, UUID linkedAccountId, UUID reference, LegType type) para validar las tareas sin sesión. Para operaciones técnicas, emitir desde Transfer un permiso firmado por orden y etapa solo tras validar el registro. Incluir audiencia, cuenta, referencia, tipo, importe y expiración de 60 s.

```java
assertThat(lookupReference()).isEqualTo(dispatchReference());
assertThat(lookupOnMissingReceipt()).isEqualTo(UNKNOWN);
assertThat(technicalCreateStatus()).isEqualTo(403);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:transfer-service:test --tests "*.TransferAdapterTests"`
Expected: FAIL en `routesByOriginalReference` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Resolver proveedor y cuenta desde el vínculo, conservar la referencia de débito para la devolución y correlación para todas las llamadas. Actualizar el doble y los consumidores del lookup en el mismo cambio.
- [ ] **Step 4: Integrar y proteger los límites** Usar cliente HTTP de Spring con límites de espera. Separar token de petición y Client Credentials. Activar adaptadores solo con demo apagada y perfil integrado explícito para evitar colisión con dobles.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:transfer-service:test`
Expected: BUILD SUCCESSFUL con `routesByOriginalReference` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/port/TransferProvider.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/ConsentAccounts.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/IntegrationProvider.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/ServiceIdentity.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/config/RecoveryConfiguration.java', 'apps/backend/transfer-service/src/main/resources/application.yml', 'apps/backend/transfer-service/build.gradle.kts', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/WalletSimulator.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/OperationContext.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/OperationGrantIssuer.java', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/TransferAdapterTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(transfer): conecta los puertos con Consent e Integration" -- $files
```
Expected: commit local de transfer sin cambios de otras tareas.

### Task 7: Intención temporal y registro único

**Files:**
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/domain/TransferIntent.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/persistence/TransferIntentRepository.java`
- Create: `apps/backend/transfer-service/src/main/resources/db/migration/V6__transfer_intent.sql`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferRegistrationService.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java`
- Test: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/TransferIntentTests.java`

**Interfaces:**
- Consumes: RegisterTransfer.requestHash(), Clock, registro con clave por sujeto y validación de cuentas de tarea 6.
- Produces: TransferIntentService.review(RegisterTransfer command) → TransferIntent y confirm(UUID intentId, RegisterTransfer command) → TransferOrder. Revisión sin escrituras de proveedor.

- [ ] **Step 1: Escribir `replaysAfterIntentExpiry`** Probar intención ajena, ausente, vencida a 300 s, dos alias, otra moneda, saldo insuficiente y fallo tras consumir con rollback.

```java
assertThat(ordersAfterConcurrentConfirm()).isOne();
assertThat(replayAfterExpiry()).isEqualTo(originalId());
assertThat(changedAmountStatus()).isEqualTo(409);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:transfer-service:test --tests "*.TransferIntentTests"`
Expected: FAIL en `replaysAfterIntentExpiry` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Persistir sujeto, UUID, clave, huella, cuentas externas verificadas, moneda, importe y vencimiento. Validar capacidades y saldo disponible, sin equiparar saldo contable a disponible sin garantía explícita del simulador.
- [ ] **Step 4: Integrar y proteger los límites** Para una nueva orden revalidar y consumir intención bajo bloqueo en la transacción del alta y outbox. Releer la clave tras esperar el bloqueo. Resolver repeticiones por sujeto y huella antes de exigir intención vigente. Despachar fuera de la transacción solo si se creó la orden.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:transfer-service:test`
Expected: BUILD SUCCESSFUL con `replaysAfterIntentExpiry` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/transfer-service/src/main/java/com/interwallets/transfer/domain/TransferIntent.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/persistence/TransferIntentRepository.java', 'apps/backend/transfer-service/src/main/resources/db/migration/V6__transfer_intent.sql', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferRegistrationService.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/TransferIntentTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(transfer): vincula la confirmación a una intención de un solo uso" -- $files
```
Expected: commit local de transfer sin cambios de otras tareas.

### Task 8: Revocación parcial y reanudación

**Files:**
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferJournal.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/domain/TransferOrder.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/recovery/VerificationJob.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/RecoveryAuthorization.java`
- Create: `apps/backend/transfer-service/src/main/resources/db/migration/V7__transfer_authorization.sql`
- Modify: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferRestartTests.java`
- Modify: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/WalletSimulator.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java`
- Test: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/TransferPermissionRecoveryTests.java`

**Interfaces:**
- Consumes: Operación completa de tarea 6 e intención de tarea 7. Consent verifica vigencia por cuenta.
- Produces: RecoveryAuthorization.decide(TransferOrder order, LegType type, boolean lookup) → ALLOW, WAIT_PERMISSION o RECONFIRM. TransferIntentService.resume(UUID orderId, UUID intentId, String subject) → TransferOrder y reviewResume(UUID orderId, String subject, UUID key) → TransferIntent.

- [ ] **Step 1: Escribir `resumesOnlyUnsentCredit`** Simular pérdida de respuesta tras acreditar, dos consultas inconclusas y reinicio. Comprobar un crédito y cero devoluciones. Probar revocación del origen y del destino por separado, caída antes del envío, rechazo de devolución y competencia entre job y consulta manual.

```java
assertThat(debits()).isOne();
assertThat(creditsBeforeReconfirmation()).isZero();
assertThat(creditsAfterReconfirmation()).isOne();
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:transfer-service:test --tests "*.TransferPermissionRecoveryTests"`
Expected: FAIL en `resumesOnlyUnsentCredit` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Evaluar antes de cada llamada. Débito y crédito nuevos requieren ambas autorizaciones. Una consulta requiere la del proveedor afectado. Devolver solo al origen autorizado tras rechazo definitivo. Conservar etapa, referencia y motivo de suspensión. Reprogramar con espera creciente acotada y alertar tras 30 min. Usar la misma orden al revisar con orderId, validar la huella original, sin exigir saldo para un débito ya completado.
- [ ] **Step 4: Integrar y proteger los límites** Renovado el permiso, consultar lo ya enviado. Si el crédito nunca salió tras la suspensión, exigir intención nueva asociada a la misma orden y TOTP vigente. Reservar la etapa una sola vez y continuar sin otro débito. Si nada se debitó, exigir nueva autorización antes de iniciar.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:transfer-service:test`
Expected: BUILD SUCCESSFUL con `resumesOnlyUnsentCredit` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferJournal.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/domain/TransferOrder.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/recovery/VerificationJob.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/RecoveryAuthorization.java', 'apps/backend/transfer-service/src/main/resources/db/migration/V7__transfer_authorization.sql', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferRestartTests.java', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/WalletSimulator.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/TransferPermissionRecoveryTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(transfer): controla la recuperación por permiso y etapa" -- $files
```
Expected: commit local de transfer sin cambios de otras tareas.

### Task 9: Contrato HTTP persistente y compatibilidad

**Files:**
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/api/TransferController.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/api/TransferResponses.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/PersistentTransferOperations.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferStatusReader.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java`
- Modify: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/config/RecoveryConfiguration.java`
- Create: `apps/backend/transfer-service/src/main/java/com/interwallets/transfer/security/TransferAssurance.java`
- Test: `apps/backend/transfer-service/src/test/java/com/interwallets/transfer/PersistentTransferApiTests.java`

**Interfaces:**
- Consumes: Tareas 1, 7 y 8. Preservar GET y POST /api/transfers y POST /api/transfers/{id}/check.
- Produces: POST /api/transfers/intents con {account,destination,cents,orderId?} e Idempotency-Key → {intentId,expiresAt,account,destination,cents,currency}. POST /api/transfers añade intentId y orderId opcional para reanudar. GET /api/transfers/accounts → [{id,providerCode,maskedRef,currency}].

- [ ] **Step 1: Escribir `rejectsDirectSendWithoutIntent`** Verificar 409 por conflicto, solo lectura, identidad técnica, campos faltantes, misma orden tras reintento y rutas de demo intactas. Comprobar envío con PostgreSQL y adaptadores HTTP controlados.

```java
assertThat(directSendWithOtp()).isEqualTo(400);
assertThat(foreignCheck()).isEqualTo(404);
assertThat(staleOtp()).isEqualTo(403);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:transfer-service:test --tests "*.PersistentTransferApiTests"`
Expected: FAIL en `rejectsDirectSendWithoutIntent` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Exponer PersistentTransferOperations.send(String subject, UUID key, UUID intentId, UUID orderId, TransferDraft draft) → TransferResult. Mantener DTO y controlador compatibles con mock mediante delegación separada. Validar autorización, clave e intención, sin fiarse de moneda o sujeto del cliente.
- [ ] **Step 4: Integrar y proteger los límites** Entregar historial propio descendente con currency, estado y nextAction opcional RENEW o RECONFIRM. Mantener balances vacío para persistencia y usar Query en web. Activar un único TransferCheck por perfil y preservar 503 sin adaptadores.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:transfer-service:test`
Expected: BUILD SUCCESSFUL con `rejectsDirectSendWithoutIntent` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/transfer-service/src/main/java/com/interwallets/transfer/api/TransferController.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/api/TransferResponses.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/PersistentTransferOperations.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferStatusReader.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/config/RecoveryConfiguration.java', 'apps/backend/transfer-service/src/main/java/com/interwallets/transfer/security/TransferAssurance.java', 'apps/backend/transfer-service/src/test/java/com/interwallets/transfer/PersistentTransferApiTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(transfer): habilita la API persistente con confirmación explícita" -- $files
```
Expected: commit local de transfer sin cambios de otras tareas.

### Task 10: Auditoría y validación de eventos

**Files:**
- Modify: `apps/backend/audit-service/src/main/java/com/interwallets/audit/infrastructure/messaging/AuditEventsConfiguration.java`
- Create: `apps/backend/audit-service/src/main/java/com/interwallets/audit/infrastructure/messaging/TransferEventConsumer.java`
- Create: `apps/backend/audit-service/src/main/java/com/interwallets/audit/infrastructure/persistence/TransferAuditStore.java`
- Create: `apps/backend/audit-service/src/main/resources/db/migration/V2__transfer_audit.sql`
- Modify: `apps/backend/audit-service/src/main/resources/application.yml`
- Modify: `apps/backend/docker-compose.yml`
- Modify: `apps/backend/transfer-service/src/main/resources/application.yml`
- Modify: `apps/backend/audit-service/build.gradle.kts`
- Test: `apps/backend/audit-service/src/test/java/com/interwallets/audit/TransferAuditTests.java`

**Interfaces:**
- Consumes: Envelope v1 de TransferEventSender con eventId, orderId, sequence, type, schemaVersion, occurredAt, source, correlationId y payload.
- Produces: TransferEventConsumer.accept(byte[] value) → void. Grupo audit-transfer-v1 sobre transfer.events, independiente de audit.events.

- [ ] **Step 1: Escribir `deduplicatesOutOfOrderEvents`** Cubrir los siete tipos de evento, versión inválida, secuencia en conflicto, productor ajeno e interrupción del broker. Revalidar publicación con OutboxDeliveryTests.

```java
assertThat(sequencesAfter(3,1,3,2)).containsExactly(1,2,3);
assertThat(countForDuplicateId()).isOne();
assertThat(unauthorizedWrites()).isZero();
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `./gradlew.bat :backend:audit-service:test --tests "*.TransferAuditTests"`
Expected: FAIL en `deduplicatesOutOfOrderEvents` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Restringir publicación a la identidad del productor mediante permisos del broker en entorno integrado. Validar origen, versión, tipo, UUID y coherencia de clave. Aislar inválidos con diagnóstico sin payload sensible.
- [ ] **Step 4: Integrar y proteger los límites** Insertar un único registro append-only por eventId con unicidad adicional por orden y secuencia, conservar correlación y reconstruir ordenando por sequence. Confirmar tras commit. En reinicio deduplicar sin repetir efectos.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `./gradlew.bat :backend:audit-service:test`
Expected: BUILD SUCCESSFUL con `deduplicatesOutOfOrderEvents` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/backend/audit-service/src/main/java/com/interwallets/audit/infrastructure/messaging/AuditEventsConfiguration.java', 'apps/backend/audit-service/src/main/java/com/interwallets/audit/infrastructure/messaging/TransferEventConsumer.java', 'apps/backend/audit-service/src/main/java/com/interwallets/audit/infrastructure/persistence/TransferAuditStore.java', 'apps/backend/audit-service/src/main/resources/db/migration/V2__transfer_audit.sql', 'apps/backend/audit-service/src/main/resources/application.yml', 'apps/backend/docker-compose.yml', 'apps/backend/transfer-service/src/main/resources/application.yml', 'apps/backend/audit-service/build.gradle.kts', 'apps/backend/audit-service/src/test/java/com/interwallets/audit/TransferAuditTests.java')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(audit): consume eventos de transferencias sin duplicados" -- $files
```
Expected: commit local de audit sin cambios de otras tareas.

### Task 11: Acceso reforzado y alcance de vinculación

**Files:**
- Modify: `apps/web/lib/access/auth.ts`
- Modify: `apps/web/lib/access/sign-in.ts`
- Create: `apps/web/lib/access/step-up.ts`
- Modify: `apps/web/lib/wallets/request-wallets.ts`
- Modify: `apps/web/app/(private)/wallets/_components/wallet-card.tsx`
- Modify: `apps/web/app/(private)/wallets/_components/wallets-view.tsx`
- Test: `apps/web/lib/access/step-up.test.ts`

**Interfaces:**
- Consumes: Realm de tarea 1 y vínculo de tarea 3.
- Produces: requestStepUp(returnPath: string): Promise<void> y linkProvider(id: string, scope: "READ" | "TRANSFER"): Promise<void>.

- [ ] **Step 1: Escribir `requiresFreshOtp`** Cubrir refresh sin segundo factor, redirección cancelada, alcance insuficiente y retorno a una ruta ajena al sitio.

```ts
expect(needsOtp(299)).toBe(false);
expect(needsOtp(300)).toBe(true);
expect(defaultScope).toBe("READ");
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `pnpm test:web apps/web/lib/access/step-up.test.ts`
Expected: FAIL en `requiresFreshOtp` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Solicitar nivel 2 en el flujo OIDC de Auth.js, conservar solo retorno local validado. Recuperar el borrador sin enviar automáticamente al volver. Nunca exponer tokens en el navegador.
- [ ] **Step 4: Integrar y proteger los límites** Ofrecer READ inicialmente y TRANSFER explícito. Permitir ampliar sin desvincular, mostrar expiración y exigir verificación para vincular, renovar o ampliar.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `pnpm test:web`
Expected: PASS en Vitest con `requiresFreshOtp` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/web/lib/access/auth.ts', 'apps/web/lib/access/sign-in.ts', 'apps/web/lib/access/step-up.ts', 'apps/web/lib/wallets/request-wallets.ts', 'apps/web/app/(private)/wallets/_components/wallet-card.tsx', 'apps/web/app/(private)/wallets/_components/wallets-view.tsx', 'apps/web/lib/access/step-up.test.ts')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(web): solicita segundo factor y alcance de vinculación" -- $files
```
Expected: commit local de web sin cambios de otras tareas.

### Task 12: Confirmación web y recuperación de la clave

**Files:**
- Modify: `apps/web/lib/server/bff-routes.ts`
- Modify: `apps/web/app/api/bff/[...path]/route.ts`
- Modify: `apps/web/lib/transfers/request-transfers.ts`
- Create: `apps/web/lib/transfers/transfer-intent.ts`
- Modify: `apps/web/app/(private)/transfers/_components/transfer-form.tsx`
- Modify: `apps/web/app/(private)/transfers/_components/transfers-view.tsx`
- Create: `apps/web/lib/transfers/types.ts`
- Modify: `apps/web/app/(private)/transfers/page.tsx`
- Test: `apps/web/lib/transfers/transfer-intent.test.ts`

**Interfaces:**
- Consumes: Contrato de tarea 9 y requestStepUp de tarea 11.
- Produces: reviewTransfer(draft: TransferDraft, key: string, orderId?: string): Promise<TransferIntent> y confirmTransfer(intent: TransferIntent, key: string): Promise<TransferResult>.

- [ ] **Step 1: Escribir `keepsKeyOnLostResponse`** Probar que EUR sin destino muestra explicación, edición invalida intención, cancelación no envía, doble clic produce un POST y 409 no crea clave automáticamente. Preservar rutas de demo con un modo integrado explícito en la configuración de la web.

```ts
expect(keyAfterReload).toBe(originalKey);
expect(sendCallsBeforeConfirm).toBe(0);
expect(destinations("A-0001")).toEqual(["A-0003","B10003"]);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `pnpm test:web apps/web/lib/transfers/transfer-intent.test.ts`
Expected: FAIL en `keepsKeyOnLostResponse` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Permitir en el BFF solo los nuevos métodos y rutas públicos. Conservar la clave y enlazar la correlación de cada petición con la correlación original de la orden. Elegir cuentas autorizadas por UUID, filtrar por moneda y mostrar importe, moneda y comisión cero.
- [ ] **Step 4: Integrar y proteger los límites** Conservar clave, datos revisados e intención en almacenamiento temporal de la pestaña aislado por sesión. Limpiar al salir o resolver. Ante respuesta perdida consultar y repetir el mismo envío solo con la misma clave. Restaurar el contexto tras TOTP sin omitir confirmación.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `pnpm test:web`
Expected: PASS en Vitest con `keepsKeyOnLostResponse` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/web/lib/server/bff-routes.ts', 'apps/web/app/api/bff/[...path]/route.ts', 'apps/web/lib/transfers/request-transfers.ts', 'apps/web/lib/transfers/transfer-intent.ts', 'apps/web/app/(private)/transfers/_components/transfer-form.tsx', 'apps/web/app/(private)/transfers/_components/transfers-view.tsx', 'apps/web/lib/transfers/types.ts', 'apps/web/app/(private)/transfers/page.tsx', 'apps/web/lib/transfers/transfer-intent.test.ts')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(web): confirma la intención y conserva la clave ante fallos" -- $files
```
Expected: commit local de web sin cambios de otras tareas.

### Task 13: Query, historial y actualización visible

**Files:**
- Create: `apps/web/lib/transfers/transfer-refresh.ts`
- Modify: `apps/web/app/(private)/transfers/_components/transfers-view.tsx`
- Modify: `apps/web/app/(private)/transfers/_components/transfer-history.tsx`
- Modify: `apps/web/lib/transfers/request-transfers.ts`
- Test: `apps/web/lib/transfers/transfer-refresh.test.ts`

**Interfaces:**
- Consumes: TransferResult y GET /api/transfers de tarea 9, /api/bff/balances y /api/bff/movements existentes.
- Produces: refreshTransferData(result: TransferResult, signal: AbortSignal): Promise<RefreshResult> con estado independiente de lecturas parciales.

- [ ] **Step 1: Escribir `preservesCompletedOnPartialRead`** Simular saldo parcial, caída de movimientos, llegada tardía de una respuesta, cierre de pantalla y resolución automática de una pendiente al cabo de 15 s.

```ts
expect(view.status).toBe("completed");
expect(view.missingBalance).toBeUndefined();
expect(sendCalls).toBe(1);
```

- [ ] **Step 2: Comprobar el fallo inicial**

Run: `pnpm test:web apps/web/lib/transfers/transfer-refresh.test.ts`
Expected: FAIL en `preservesCompletedOnPartialRead` por ausencia del comportamiento descrito o del contrato nuevo.

- [ ] **Step 3: Implementar el contrato** Mostrar moneda por registro, aviso y detalle. Conservar tipo de saldo y fecha. Refrescar ambas lecturas al completar o compensar, mostrar motivo al rechazar y leer datos disponibles si está pendiente. Ignorar respuestas obsoletas.
- [ ] **Step 4: Integrar y proteger los límites** Sondear historial propio cada 15 s solo con pendientes visibles y actualizar al volver. Cancelar al salir. Ofrecer check manual y acciones RENEW y RECONFIRM. Query carece de caché de resultados en la base revisada. Si al ejecutar ya existe caché, invalidar al debitar, completar y compensar, evitando inferir cuentas solo desde orderId. En la base actual no corresponde añadir un consumidor vacío.

- [ ] **Step 5: Ejecutar la suite completa**

Run: `pnpm test:web`
Expected: PASS en Vitest con `preservesCompletedOnPartialRead` aprobado y cero omisiones.

- [ ] **Step 6: Registrar solo los archivos indicados**

```powershell
$files = @('apps/web/lib/transfers/transfer-refresh.ts', 'apps/web/app/(private)/transfers/_components/transfers-view.tsx', 'apps/web/app/(private)/transfers/_components/transfer-history.tsx', 'apps/web/lib/transfers/request-transfers.ts', 'apps/web/lib/transfers/transfer-refresh.test.ts')
git --literal-pathspecs add -- $files
git --literal-pathspecs commit -m "feat(web): refresca saldos y movimientos sin repetir órdenes" -- $files
```
Expected: commit local de web sin cambios de otras tareas.

### Task 14: Verificación integrada y evidencia del TFM

**Files:**
- Create: `deploy/compose.transfer-test.yml`
- Create: `scripts/transfer/verify.ps1`
- Test: `scripts/transfer/transfer-flow.js`
- Create: `docs/implementation/transfer-ms-build1/integration-4-e2e-results.md`

**Interfaces:**
- Consumes: servicios de tareas 1–13, Docker, JDK 25, pnpm 10.33.3 y Playwright CLI. Credenciales efímeras por entorno.
- Produces: `./scripts/transfer/verify.ps1 -Scenario All` devuelve 0 solo si hay evidencia persistente y ninguna prueba omitida. Acepta también `-Scenario Smoke`.

- [ ] **Step 1: Escribir la prueba de control negativo** Crear el verificador y el recorrido de Playwright con cuenta sintética y comprobaciones de base en PowerShell. El recorrido abre Transferencias, vincula con segundo factor, revisa, confirma y recupera el identificador desde el historial. Consultar únicamente por esa orden y su correlación.

```powershell
if ($orderCount -ne 1 -or $debitCount -ne 1 -or $creditCount -ne 1 -or $auditCount -ne 3) {
    throw 'No se acreditó una única transferencia persistente'
}
```

- [ ] **Step 2: Ejecutar en modo demo aislado** Usar en el verificador un proyecto Compose temporal de nombre único, puertos libres, volúmenes nuevos y sin nombres de contenedor compartidos. Inicialmente ejecutar la demo y comprobar que el historial en memoria resulta insuficiente.

Run: `./scripts/transfer/verify.ps1 -Scenario Smoke`
Expected: FAIL con «No se acreditó una única transferencia persistente» tras completar el recorrido sintético de la demo.

- [ ] **Step 3: Activar el perfil de prueba** Combinar las definiciones de infraestructura y aplicaciones con el archivo de prueba. Usar `TRANSFER_MOCK_ENABLED=false`, `TRANSFER_VERIFICATION_ENABLED=true`, `TRANSFER_OUTBOX_ENABLED=true` y perfil integrado, con credenciales de servicio y permisos Kafka de prueba. Esperar disponibilidad de Keycloak, registro en Eureka, gateway y servicios. Usar el cliente web integrado y el segundo factor de prueba sin persistir secretos ni capturar códigos.
- [ ] **Step 4: Ampliar la matriz** Probar ARS 100 entre A-0001 y B10003, A-0001 y A-0003 y USD 100 entre A-0002 y B10001, también a la inversa. Comparar diferencias de −100 y +100 por moneda, cero comisión, un movimiento por lado y eventos 1–3. Verificar rechazo sin cambios para cuenta ajena, READ, alias, monedas distintas, TOTP vencido y falta de confirmación.
- [ ] **Step 5: Comprobar fallos** Reproducir dos órdenes de USD 300 sobre USD 480, respuesta perdida tras acreditar, reinicio, compensación y revocación parcial con los dobles de las suites 4, 7 y 8. Contrastar en la suite 10 los eventos repetidos y desordenados. Identificar en el informe cada evidencia de dobles por separado de las pruebas de navegador.
- [ ] **Step 6: Ejecutar y documentar** Conservar solo resultados sanitizados, tiempos observados, versiones, conteos y referencias sintéticas. Esperar la publicación asíncrona con plazo acotado. Cerrar la sesión de navegador y retirar exclusivamente los recursos temporales creados por el verificador, incluso tras fallo.

Run: `./scripts/transfer/verify.ps1 -Scenario All`
Expected: salida 0 y evidencia de cada caso, sin duplicados, filtración de datos ni operaciones pendientes presentadas como exitosas.

- [ ] **Step 7: Registrar el ensayo**

```powershell
$files = @('deploy/compose.transfer-test.yml','scripts/transfer/verify.ps1','scripts/transfer/transfer-flow.js','docs/implementation/transfer-ms-build1/integration-4-e2e-results.md')
git add -- $files
git commit -m "test(transfer): verifica la integración entre cuentas propias" -- $files
```
Expected: commit local con recorrido, entorno y resultados sanitizados.

## 2. Verificación final

**[SPEC]**
Ejecutar en serie y registrar comando, salida y omisiones. En PowerShell usar el wrapper de Windows. En los scripts Bash de ejecución invocar los comandos PowerShell mediante `pwsh -NoProfile -Command` y propagar el código de salida.

| Comando desde la raíz | Expected |
| --- | --- |
| `./gradlew.bat test --rerun-tasks` | BUILD SUCCESSFUL, sin omisiones en las suites de integración |
| `pnpm exec nx show projects` | Incluye los proyectos afectados |
| `pnpm lint` | Sin errores nuevos |
| `pnpm format:check` | Salida 0 o incidencia abierta con lista de archivos y comparación con la base |
| `pnpm typecheck` | Salida 0 |
| `pnpm test:web` | Suites aprobadas |
| `pnpm build` | Tareas completadas |
| `git diff --check` | Sin errores de espacios |

**[NOTE]**
La fase 6 registró discrepancias de formato en la web. Un fallo sigue siendo un fallo aunque sea preexistente. Separar hallazgos ajenos, revisar análisis estático y dependencias antes de declarar cumplimiento y no editar archivos fuera del alcance. Revisar la rama completa, incluyendo permisos técnicos, confirmación, revocación y coherencia de saldos, antes de cualquier integración.

## 3. Historial de cambios

**[NOTE]**
- 0.1.0 · Primer plan de integración posterior a la fase 6. Pendiente de revisión y autorización de ejecución.
