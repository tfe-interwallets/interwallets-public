# Integración 4 · Verificación de Transferencias
**Version 0.2.0** · InterWallets · 2026-12-15 · Fase 6.1

---

## AI READING INSTRUCTION

Leé `[SPEC]` para reproducir la verificación, `[NOTE]` para interpretar resultados, `[BUG]` para fallos observados y `[?]` para decisiones pendientes del equipo.

[Plan por fases](integration-4-full-plan.md) · [Matriz de requisitos](integration-4-requirements-gap-analysis.md) · [Especificación](integration-4-transfer-service-spec.md)

---

## 1. Resultado del módulo

**[NOTE]**
Sobre `48451bc` con las pruebas de fase 6, Gradle ejecutó 70 pruebas en 12 clases, sin fallos, errores ni omisiones. El artefacto se compiló correctamente. JaCoCo registró 522 de 561 líneas (93,05 %) y 192 de 252 ramas (76,19 %). Los proveedores son dobles en memoria. PostgreSQL y Kafka se ejecutaron en contenedores aislados.

| Escenario | Resultado observado |
| --- | --- |
| Contrato y demo | Se validaron autenticación, permisos, entradas, compatibilidad y bloqueo de la demo deshabilitada. |
| Registro y ejecución | La misma clave y solicitud recuperan la orden. Cambiar el importe con esa clave no produce otro débito. Dos vínculos de la misma cuenta externa se rechazan. |
| Concurrencia | En el simulador, dos órdenes de USD 300 sobre USD 480 no sobregiran la cuenta. Dos envíos simultáneos con la misma clave ejecutan una sola orden. |
| Rechazo | Un débito rechazado evita el crédito. El rechazo definitivo del crédito provoca una devolución. La consulta manual concurrente con la tarea automática no duplica la devolución. |
| Crédito sin respuesta | Tras dos consultas inconclusas y un reinicio de Spring con la misma base, la tarea de verificación confirmó el crédito en la tercera consulta. Hubo un débito, un crédito y cero devoluciones. Los saldos finalizaron en USD 380 y USD 9.976,54. |
| Kafka tras reinicio | Se observaron `TransferCreated`, `TransferDebited`, `TransferPendingVerification` y `TransferCompleted` con clave de orden, correlación común, secuencias 1 a 4 e identificadores distintos. |
| Outbox | Las pruebas específicas cubrieron siete tipos de evento, indisponibilidad del broker, reenvío con identidad estable, reservas concurrentes y vencimiento de reservas. |

**[NOTE]**
[Reinicio](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferRestartTests.java) usa un reloj controlado e invoca la tarea al avanzar diez segundos lógicos. El [consumidor de prueba](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferEventProbe.java) observa el tópico, independientemente de las filas del outbox. El ensayo prueba recuperación de estado entre contextos. No mide el arranque de un proceso ni la periodicidad del planificador desplegado.

## 2. Piloto local

**[NOTE]**
El [piloto](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferPilot.java) realiza un calentamiento y 20 muestras secuenciales por escenario. Las 80 muestras cumplieron las aserciones de estado, intentos y conservación del total de USD 10.356,54. El p95 corresponde a la muestra 19 en orden ascendente.

| Escenario | Mediana (ms) | p95 (ms) | Intentos de débito / crédito / devolución / consulta por orden |
| --- | ---: | ---: | --- |
| Éxito | 34,852 | 38,184 | 1 / 1 / 0 / 0 |
| Fondos insuficientes | 19,598 | 21,268 | 1 / 0 / 0 / 0 |
| Compensación | 42,838 | 44,473 | 1 / 1 / 1 / 0 |
| Confirmación de crédito pendiente | 10,013 | 11,015 | 1 / 1 / 0 / 1 |

**[NOTE]**
Las primeras tres filas miden la ejecución del caso de uso. La última mide solo la consulta que resuelve el pendiente, excluyendo el envío y la espera previa. Se excluyen gateway, red de proveedores, entrega asíncrona y experiencia de usuario. Estas cifras describen una corrida local y no fijan umbrales de aceptación.

## 3. Reproducción

**[SPEC]**
Usar JDK 25, Docker activo, Node 24 y pnpm 10.33.3 desde la raíz. En esta corrida se usaron JDK 25.0.3, Node 24.22.1, PostgreSQL 17 Alpine y Kafka 4.0.0. Esperar a que termine Gradle antes de iniciar Nx. La opción `--offline` requiere las dependencias de Gradle en caché.

```powershell
pnpm install --frozen-lockfile
./gradlew.bat :backend:transfer-service:clean :backend:transfer-service:test :backend:transfer-service:build --rerun-tasks --offline --console=plain
pnpm exec nx show projects
pnpm lint
pnpm format:check
pnpm typecheck
$env:NX_DAEMON = 'false'
$env:NX_SKIP_NX_CACHE = 'true'
$env:NX_PARALLEL = '2'
pnpm build
```

**[NOTE]**
Consultar bajo `apps/backend/transfer-service/build/` los resultados de la corrida del módulo antes de otra compilación. Gradle genera `reports/tests/test/index.html`, `test-results/test/TEST-*.xml` (buscar `Transfer pilot`), `reports/jacoco/test/html/index.html` y `reports/jacoco/test/jacocoTestReport.xml`. Confirmar cero omisiones, ya que las pruebas de contenedores pueden omitirse sin Docker.

## 4. Monorepo

**[NOTE]**
Nx reconoció 16 proyectos. El chequeo de tipos pasó tras restaurar las dependencias con el lockfile intacto. Lint terminó sin errores y con seis advertencias por símbolos sin uso en `apps/web/app/(private)/_components/profile-menu.tsx`. `pnpm build` completó las 175 tareas con la caché de Nx desactivada.

**[BUG]**
Al solapar Gradle y Nx, Windows informó un archivo bloqueado, tres pruebas encontraron un esquema sin `event_sequence` y JaCoCo detectó clases distintas de las ejecutadas. La compilación limpia y aislada de Transfer pasó sin cambios de código. Evitar que ambos procesos escriban en el mismo directorio de compilación.

**[BUG]**
`pnpm format:check` falló en ocho archivos de web sin diferencias respecto de la base local `d459de6`. Coordinar con el equipo el formateo de estos archivos bajo `apps/web/` y repetir el control.

- `app/(private)/balances/_components/balances-components.test.tsx`
- `app/(private)/wallets/_components/wallet-card.test.tsx`
- `app/(public)/login/_components/access-form.tsx`
- `app/api/bff/[...path]/route.test.ts`
- `lib/access/auth.test.ts`
- `lib/access/session-policy.test.ts`
- `lib/access/session-policy.ts`
- `lib/server/auth-token.test.ts`

## 5. Límites y decisiones pendientes

**[?]**
- **Integration** debe ofrecer escrituras idempotentes y consulta por referencia. Sin evidencia concluyente la orden permanece pendiente y continúa la verificación automática cuando está habilitada.
- **Consent y Keycloak** deben validar titularidad, vigencia, alcance de transferencia frente a solo lectura y autenticación reforzada reciente. Falta acordar la identidad de servicio para la verificación automática.
- **Web y gateway** deben validar confirmación, moneda, movimientos y saldos de ambas cuentas. El envío persistente se probó desde Java. La demo HTTP sigue activa por defecto y desactivarla no conecta el envío persistente.
- **Auditoría** debe acordar cómo consumir `transfer.events` desde su integración actual con `audit.events`, deduplicar por identificador y controlar la secuencia por orden. La entrega es al menos una vez.
- **Equipo** debe revisar análisis estático y de dependencias, pruebas integradas y evaluación con usuarios antes de declarar cumplimiento integral del TFM. La verificación persistente y la publicación del outbox siguen desactivadas por defecto. No se desplegaron cambios.

## 5.1. Regresión de la fase 6.1

**[NOTE]**
Sobre la base `782ce8e` con las correcciones de esta fase y `main` en `65a6788`, se ejecutó desde la raíz `./gradlew.bat :backend:transfer-service:build --rerun-tasks --max-workers=4 --console=plain` con Java 25 y Docker. Pasaron 80 pruebas en 16 clases, sin errores, fallos ni omisiones. JaCoCo registró 537 de 563 líneas (95,38 %) y 215 de 254 ramas (84,65 %). Son métricas del módulo completo. El Quality Gate de SonarQube queda pendiente.

**[BUG]**
Antes del ajuste, la prueba con PostgreSQL 17 y datos V1 no produjo la consulta manual de un crédito pendiente. El reenvío con destino desvinculado lanzó `UnknownAccountException`. Ambas pruebas pasaron después del ajuste. La recuperación manual y la automática resolvieron un crédito cada una, sin operaciones monetarias adicionales y con secuencia inicial 1 para órdenes sin eventos previos.

**[SPEC]**
Para revisar datos pendientes sin evidencia suficiente, identificar órdenes en `PENDING_VERIFICATION` con `next_check_at IS NULL` y contrastar sus etapas y referencias con el proveedor antes de intervenir. No emitir una devolución basándose solo en la ausencia de respuesta.

## 6. Historial de cambios

**[NOTE]**
- 0.2.0 · Resultados del módulo tras actualizar main y corregir la recuperación.
- 0.1.0 · Evidencia local de la fase 6, piloto y validaciones pendientes.
