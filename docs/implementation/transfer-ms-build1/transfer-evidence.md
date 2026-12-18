# Integración 4 · Evidencias de Transferencias para el TFM

**Versión 1.1.0** · 17 de diciembre de 2026 · Bloque 3

## AI READING INSTRUCTION

Leé [SPEC] como criterio de aceptación, [NOTE] como resultado observado y [?] como límite de la evidencia. Consultá la [línea de base de fase 6.1](integration-4-requirements-gap-analysis.md) para el alcance histórico.

**[NOTE]**
Fuente oficial consultada en modo de lectura el 17 de diciembre de 2026, *Documento Final.docx* de OneDrive personal, versión modificada el 18 de diciembre a las 01:36 UTC. Se contrastaron RES-03, los casos CU-06 y CU-07, los criterios RF-21 a RF-32, la tabla 28 del apartado 4.3.1.1 y la tarea T6c. Se omite el enlace privado del archivo.

**[SPEC]**
CU-06 comprende la revisión, confirmación y ejecución entre cuentas propias (RF-21 a RF-31). CU-07 comprende la consulta del estado y el historial del titular, incluidas las órdenes pendientes (RF-26 y RF-32).

## 1. Alcance de la evaluación

**[SPEC]**
RES-03 limita el envío a cuentas del mismo titular en la misma moneda y sin comisión. OE3 cubre el recorrido funcional, OE4 los controles de acceso, OE5 la corrección y OE6 la recuperación. La prueba técnica no sustituye la evaluación de usabilidad de OE8.

**[NOTE]**
Versión del despliegue evaluado [f5e9a08](https://github.com/tfe-interwallets/interwallets/commit/f5e9a0869b9fee84f4e59d6b8c23894e88ceab8a). Los resultados separan tres entornos.

| Evidencia | Ejecución | Resultado observable |
| --- | --- | --- |
| E1 · Integración local | [Playwright](../../../scripts/transfer/transfer-flow.js) y [verificador SQL](../../../scripts/transfer/verify.ps1), escenario All con OTP empaquetado | Seis órdenes completadas, seis débitos, seis créditos y 18 eventos correlacionados. Salida 0 y eliminación del proyecto temporal. |
| E2 · Identidad aislada | [Laboratorio en GitHub](https://github.com/tfe-interwallets/interwallets/actions/runs/49719595762) | Alta TOTP, rechazo de código inválido, segundo acceso, lector sin escritura, preparación repetible y vuelta al flujo anterior. |
| E3 · Servidor | [Respaldo restaurado](https://github.com/tfe-interwallets/interwallets/actions/runs/49722099395), [preparación](https://github.com/tfe-interwallets/interwallets/actions/runs/49723223842), [identidad](https://github.com/tfe-interwallets/interwallets/actions/runs/49723428761), [activación](https://github.com/tfe-interwallets/interwallets/actions/runs/49723620844) y [verificación posterior](https://github.com/tfe-interwallets/interwallets/actions/runs/49724088543) | Modo activo persistido, once imágenes saludables, cliente técnico con tres permisos, Eureka, outbox y verificación habilitados. Topic con tres particiones y consumidor de Audit estable. |

### 1.1. Primera ejecución E1 del 16 de diciembre con datos sintéticos

**[NOTE]**
Cada fila representa un envío de 100 unidades. Se contrastó una reducción de 100 en origen y un aumento de 100 en destino. La suma de ambos saldos se conservó por operación. Los prefijos identifican solo órdenes de la base desechable de esta ejecución.

| Origen | Destino | Moneda | Prefijo de orden |
| --- | --- | --- | --- |
| A-0001 | B10003 | ARS | 6fc859f2 |
| B10003 | A-0001 | ARS | 9febbedc |
| A-0001 | A-0003 | ARS | 8b1fd2d0 |
| A-0003 | A-0001 | ARS | b05b39e4 |
| A-0002 | B10001 | USD | ed908c7f |
| B10001 | A-0002 | USD | 78e9a739 |

### 1.2. Repetición local del 17 de diciembre de 2026

**[NOTE]**
El ensayo completo sobre `f5e9a08` terminó con código 0 en el proyecto Docker Compose aislado `iwverifyf2749cb3af`. Playwright inició sesión con Keycloak y TOTP. La consulta anónima de cuentas devolvió 401. Se repitieron los tres pares de la tabla en ambos sentidos con órdenes nuevas.

| Control | Resultado del 17 de diciembre |
| --- | --- |
| Envíos de 100 unidades | Cuatro en ARS y dos en USD. Se completaron los seis. |
| Saldos y movimientos | Cada origen disminuyó en 100 y cada destino aumentó en 100. Se verificaron seis débitos y seis créditos con sus comprobantes. |
| Idempotencia | Cada reintento con la misma clave devolvió la orden original sin duplicar movimientos. |
| Auditoría | Se verificaron 18 eventos correlacionados, con secuencia 1, 2 y 3 para cada orden. |
| Limpieza | Compose retiró los contenedores, las redes y los volúmenes temporales. |

### 1.3. Acceso desplegado

**[NOTE]**
Las nueve comprobaciones de [smoke-test.sh](../../../deploy/scripts/smoke-test.sh) pasaron. El acceso anónimo a las cuentas de Transferencias devolvió 401. Chrome recibió el formulario de Keycloak con el cliente web, nivel 2, PKCE S256 y el retorno HTTPS previstos.

**[?]**
La prueba funcional en producción queda pendiente hasta disponer de la contraseña del usuario de prueba y completar el acceso con TOTP. Para cerrar este control, registrar el retorno a Saldos, los códigos HTTP de saldos, historial y cuentas de transferencia y la disponibilidad del formulario. Después, verificar con cuentas sintéticas autorizadas un envío, el historial, los dos movimientos y los eventos de auditoría. Un catálogo vacío puede corresponder a permisos de consulta sin autorización de envío. No registrar contraseñas, códigos, QR, tokens, identificadores personales, importes ni saldos del servidor.

### 1.4. Correcciones locales del bloque 2

**[NOTE]**
Sobre `66b4e6f`, el commit local `0b109fb` adapta el [controlador](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/api/TransferController.java), la [validación de saldos](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/infrastructure/client/IntegrationProvider.java), el [BFF](../../../apps/web/app/api/bff/%5B...path%5D/route.ts) y los [mensajes de la interfaz](../../../apps/web/lib/transfers/transfer-feedback.ts). La primera ejecución de Docker del bloque 2 registró un 502 al cargar las cuentas. La siguiente consulta devolvió 200 y la verificación terminó con salida 0. La causa del 502 queda sin determinar.

**[SPEC]**
Solo los POST de revisión y confirmación pueden devolver al navegador los [seis motivos permitidos](../../../apps/web/lib/transfers/validation-errors.ts) para HTTP 400. Una cuenta ajena, inexistente o sin autorización recibe el mismo código `account_unavailable`. Un saldo sin verificar se distingue de fondos insuficientes. El BFF descarta el detalle interno y usa `bad_request` ante un motivo desconocido.

## 2. Matriz de trazabilidad

**[NOTE]**
Las referencias a clases remiten a las [pruebas de aplicación](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application). La columna de alcance distingue la evidencia observada de las comprobaciones que requieren otro escenario.

| Objetivo y requisito | Decisión y prueba | Resultado y alcance |
| --- | --- | --- |
| OE3 · RF-21 | Enviar entre cuentas propias sin conversión. E1 | Cuatro órdenes en ARS y dos en USD. Sin comisión en los seis casos. |
| OE3, OE4 · RF-22 | Validar titularidad, moneda, consentimiento y fondos. E1 y TransferExecutionTests | READ no habilitó cuentas para envío. Se rechazaron cuentas iguales, ajenas, inválidas o de distinta moneda. El recorrido integrado también comprobó saldo insuficiente y la misma respuesta para una cuenta inexistente y una ajena. |
| OE3 · RF-23 | Separar intención y confirmación. E1 | El envío directo sin intención devolvió 400. Los envíos revisados y confirmados finalizaron. |
| OE3, OE6 · RF-24 | Conservar estados finales y pendientes. TransferExecutionTests y TransferRecoveryTests | Se verificaron éxito, rechazo y resultado incierto. El navegador local ejercitó el éxito. |
| OE5 · RF-25, RNF-09 | Reutilizar clave y contrastar la solicitud. E1 y TransferExecutionTests | El reenvío devolvió el mismo identificador. La comprobación SQL encontró un solo comprobante por etapa. Cambiar el importe no permite otro débito. |
| OE6 · RF-26, RNF-12 | Persistir referencias y recuperar tras interrupción. TransferRestartTests y TransferRecoveryTests | Se recupera la orden original. El ensayo de fallo utiliza respuestas controladas. |
| OE5 · RF-27 | Exigir confirmación de ambas etapas. E1 y TransferRecoveryTests | Las seis órdenes tienen débito y crédito confirmados. La pérdida de respuesta deja la orden verificable. |
| OE5 · RF-28, RNF-10 | Contrastar saldos, comprobantes y movimientos. E1 | Se verificaron las dos variaciones y doce movimientos de los simuladores por referencia, dirección e importe. |
| OE6 · RF-29 | Consultar antes de compensar. TransferRecoveryTests y TransferExecutionTests | El crédito incierto sigue pendiente. El fallo definitivo permite devolver el débito una vez. Verificación automática y manual probadas con fallos controlados. |
| OE5 · RF-30 | Ejecutar órdenes simultáneas. TransferExecutionTests | El doble de proveedor impidió el sobregiro y el envío duplicado. La ejecución integrada de `3608b72` también registró ambas órdenes y confirmó un único débito y crédito de USD 300. |
| OE3 · RF-31 | Distinguir rechazos. [API](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/PersistentTransferApiTests.java), [BFF](../../../apps/web/app/api/bff/%5B...path%5D/route.test.ts) e interfaz | La validación informa cuenta, moneda, capacidad o saldo. El historial distingue saldo insuficiente del rechazo genérico del proveedor cuando este no aporta más detalle. |
| OE3 · RF-32 | Consultar historial y detalle propios. E1 y TransferRecoveryTests | Se consultó el historial y la UI mostró el identificador de cada orden. Se comprobó la restricción al titular. |
| OE8 · RF-44, RNF-23/24 | Explicar el estado pendiente en el aviso y el historial. [Pruebas de interfaz](../../../apps/web/app/%28private%29/transfers/_components/integrated-transfers.test.tsx) | Se advierte contra un segundo envío y se preservan la consulta y la reanudación. Pendiente repetir T6c con participantes. |
| OE4 · RF-03 a RF-06, RF-48/49, RNF-02/36 | Separar titular, lector, consentimiento y vigencia del factor. E1, E2 y TransferPermissionRecoveryTests | El lector recibió 403. Se probaron renovación y reconfirmación en escenarios controlados. El alta de usuario RF-08 es independiente del alta del autenticador. |
| OE4, OE5 · RF-41/42/46, RNF-46 | Outbox, ACL y correlación. E1, E3 y [TransferAuditTests](../../../apps/backend/audit-service/src/test/java/com/interwallets/audit/TransferAuditTests.java) | Se verificaron secuencias 1–3, deduplicación y desorden en pruebas. El consumidor estable en producción no acredita entrega de un evento real ni rechazo de todo productor ajeno. |
| OE5 · RNF-11 | Conservar contexto monetario. E1 | La comparación de saldos no cubre por sí sola antigüedad, proveedor y tipo de saldo de todas las lecturas. |
| OE6, OE8 · RF-47, RNF-20/22/30 | [Piloto local](integration-4-verification.md) y pruebas de acceso | El piloto mide dobles de prueba. Quedan la latencia con gateway, la recuperación cronometrada de proveedores y la reevaluación con participantes. |
| OE4, OE5 · RNF-29/31/32/45 | Matriz, datos reiniciables y controles de calidad | Ver sección 3. La aprobación de SonarQube no acredita por sí sola ausencia de dependencias vulnerables. |

### 2.1. Correspondencia con la tabla 28

**[NOTE]**
Los métodos de la tabla pertenecen a [TransferExecutionTests](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferExecutionTests.java), con dos excepciones. La comprobación HTTP está en [PersistentTransferApiTests](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/PersistentTransferApiTests.java) y la recuperación tras reinicio en [TransferRestartTests](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferRestartTests.java). Se usa PostgreSQL con respuestas controladas del proveedor.

| Caso | Implementación | Prueba ejecutada |
| --- | --- | --- |
| Éxito | [Orquestación](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferExecutionService.java) | `settlesOnceAndReplaysThePersistedOrder` |
| Validación | [Revisión](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java) y autorización antes del registro | `deniesForeignMissingAndDifferentCurrencyAccountsBeforeRegistration` y `reportsSafeReviewFailuresWithoutDispatching` de PersistentTransferApiTests |
| Saldo insuficiente | [Estados](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/domain/TransferOrder.java) y rechazo del débito | `rejectedDebitDoesNotReachDestination` |
| Repetición | [Registro](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferRegistrationService.java) de clave y hash | `settlesOnceAndReplaysThePersistedOrder` y `changingTheAmountOnAReplayCannotStartAnotherDebit` |
| Concurrencia | Control de fondos en el proveedor | `concurrentOrdersCannotOverdrawTheSource` |
| Pérdida de respuesta | Recuperación con referencia persistente | `restartsWithTheOriginalReferenceAndPersistedDeadline` |
| Compensación | Reverso único tras rechazo definitivo del crédito | `definitiveCreditFailureReturnsFundsOnceBeforeRejecting` |

### 2.2. Reevaluación de T6c

**[?]**
En la sesión exploratoria registrada en el TFM, el participante interpretó la demora como un fallo. Para reevaluar la corrección, reproducir la demora con datos sintéticos y pedir al participante que explique el estado y decida qué hacer sin darle pistas. Registrar si reconoce que el resultado sigue sin confirmar, consulta la misma orden y evita un segundo envío. Comprobar después la transición al resultado final. Las pruebas de interfaz verifican el mensaje, pero la comprensión requiere una nueva sesión.

## 3. Pruebas y calidad

**[NOTE]**
Informes locales de JUnit y JaCoCo del 16 de diciembre. Selección de módulos relacionados. Las líneas cubiertas se expresan sobre líneas instrumentadas. Los recuentos incluyen otros recorridos de cada servicio. No equivalen a cobertura de requisitos ni al porcentaje de código nuevo de SonarQube.

| Módulo | Casos correctos | Líneas cubiertas / total |
| --- | ---: | ---: |
| Transfer | 125 | 891 / 945 |
| Consent | 44 | 495 / 522 |
| Integration | 39 | 342 / 438 |
| Audit | 6 | 39 / 61 |
| Keycloak OTP | 2 | 19 / 24 |
| Simulador A | 10 | 68 / 134 |
| Simulador B | 10 | 65 / 139 |
| Query | 47 | 319 / 393 |
| Gateway | 5 | 11 / 30 |
| **Total de casos** | **288** | — |

Sin errores, fallos ni omisiones en los nueve módulos. En la [PR #46](https://github.com/tfe-interwallets/interwallets/pull/46) pasaron [CI](https://github.com/tfe-interwallets/interwallets/actions/runs/49719595760), [SonarQube](https://github.com/tfe-interwallets/interwallets/actions/runs/49719595763) y [escaneo de secretos](https://github.com/tfe-interwallets/interwallets/actions/runs/49719595761). Falta adjuntar un informe de dependencias y su revisión de severidades para RNF-45.

### 3.1. Regresión del bloque 2

**[NOTE]**
La línea de base de Transfer en el TFM tiene 125 pruebas, 891/945 líneas (94,29 %) y 417/514 ramas (81,13 %). El 17 de diciembre se verificaron los siguientes resultados locales. Los recuentos de cada ejecución se mantienen separados.

| Alcance | Resultado |
| --- | --- |
| Transfer Service tras las correcciones | 127 pruebas en 22 clases, sin fallos, errores ni omisiones. JaCoCo registró 906/960 líneas (94,38 %) y 417/514 ramas (81,13 %). |
| Web en `0b109fb` | 167 pruebas en 22 archivos. Las 22 pruebas de la pantalla integrada incluyen consulta fallida con HTTP 400, 409 y 503. TypeScript y ESLint de los archivos afectados finalizaron correctamente. |
| Docker con TOTP | Cinco validaciones de entrada antes de los seis envíos correctos. La [verificación integrada](integration-4-e2e-results.md) separa los casos de concurrencia. |

### 3.2. Mediciones locales y RNF-20

**[NOTE]**
El [piloto](../../../apps/backend/transfer-service/src/test/java/com/interwallets/transfer/application/TransferPilot.java) realiza un calentamiento y veinte mediciones secuenciales por escenario. La mediana promedia las posiciones 10 y 11 y el p95 corresponde a la 19. En recuperación se mide la consulta posterior al crédito incierto. El ensayo usa PostgreSQL y un proveedor en memoria, sin pasarela ni red de los simuladores.

| Escenario | TFM, mediana / p95 (ms) | Bloque 2, mediana / p95 (ms) |
| --- | ---: | ---: |
| Éxito | 42,1 / 58,5 | 40,173 / 44,676 |
| Fondos insuficientes | 22,3 / 24,4 | 22,737 / 23,486 |
| Compensación | 51,9 / 73,4 | 53,618 / 62,805 |
| Resolución pendiente | 10,6 / 11,9 | 10,428 / 11,685 |

Los [agregados originales del bloque 2](transfer-pilot.csv) se extrajeron en microsegundos del XML de TransferExecutionTests del 17 de diciembre. Para reproducir la comparación, buscar `Transfer pilot` en `apps/backend/transfer-service/build/test-results/test/TEST-com.interwallets.transfer.application.TransferExecutionTests.xml` y dividir los valores por 1000. Cada nueva ejecución puede sobrescribir el informe.

**[?]**
El [informe de fase 6](integration-4-verification.md) conserva otro piloto sobre una versión anterior. No se localizó el informe original que sustenta los tiempos del TFM. Conservar las series por separado hasta identificar su ejecución. Los valores son descriptivos y no permiten inferir la latencia de producción ni una mejora de rendimiento.

## 4. Reproducción y defensa

**[SPEC]**
Seguir los [requisitos del laboratorio](activation-lab.md) y el [ensayo integrado](integration-4-e2e-results.md). Desde la raíz, ejecutar en serie con Docker Desktop local.

```powershell
./gradlew.bat :backend:transfer-service:test --rerun-tasks --console=plain --max-workers=3
pnpm test:web
pnpm --filter web run typecheck
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PackagedOtp -Concurrency
```

Para la defensa, mostrar el rechazo del lector, la selección de cuentas de igual moneda, la confirmación y el historial. Contrastar el resultado con los dos movimientos y la secuencia de auditoría en el laboratorio. Explicar el caso pendiente con TransferRecoveryTests. No mostrar el QR, identificadores ni datos privados del entorno desplegado.
