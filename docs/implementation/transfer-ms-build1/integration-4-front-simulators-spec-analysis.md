# Integración 4 · Análisis de la web y los simuladores
**Version 0.1.0** · InterWallets · 2026-12-14 · Etapa 0

---

## AI READING INSTRUCTION

Leé `[SPEC]` para identificar el alcance y los criterios acordados y `[BUG]` para fallos verificados. Usá `[NOTE]` como contexto y tratá `[?]` como propuesta o dependencia pendiente de validar. Esta página describe la línea de base. Para el estado posterior, consultá el [informe de verificación](integration-4-verification.md).

**Análisis previo** · [Especificación](integration-4-transfer-service-spec.md) · [Plan por fases](integration-4-full-plan.md) · [Matriz de requisitos](integration-4-requirements-gap-analysis.md)

---

**[NOTE]**
Revisión estática de `main` en `d459de6`. El análisis sigue la [estructura de Integración 3](../query-and-integration-ms-build1/integration-3-full-plan.md).

## 1. Contexto y web actual

**[NOTE]**
[El cliente de Transferencias](../../../apps/web/lib/transfers/request-transfers.ts) utiliza el BFF para obtener el resumen, enviar con `Idempotency-Key` y verificar una orden. `transfers-view.tsx` ya admite que la respuesta de verificación siga indicando `pending`. El catálogo de cuentas y los formatos de la demo siguen vinculados a Sauce, Junco y Ceibo.

**[NOTE]**
[TransferController](../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/api/TransferController.java) delega en `MockTransferStore`. El historial se pierde al reiniciar y la consulta de una pendiente fuerza el éxito. Conservar el formato actual de las respuestas reduce el riesgo de romper la pantalla, pero la compatibilidad estructural por sí sola no permite sustituir el catálogo.

## 2. Proveedores y permisos

**[NOTE]**
El catálogo de Consent ofrece A en ARS y USD, y B en USD y EUR. La pareja de prueba propuesta es A-0002 y B10001 en USD. Los identificadores externos no prueban titularidad. Los vínculos de usuarios distintos pueden apuntar a las mismas cuentas sintéticas.

**[NOTE]**
`GET /internal/consent/accounts?scope=TRANSFER` devuelve el identificador local, la cuenta externa, el proveedor y la moneda. La web vincula por defecto con READ. El permiso del token y el consentimiento del vínculo se verifican por separado.

**[NOTE]**
`InternalIntegrationController` expone saldos y movimientos. Los métodos de escritura de los adaptadores devuelven `NOT_IMPLEMENTED`. Los simuladores modifican saldo y registran movimientos, pero falta un contrato verificable de deduplicación y consulta de la operación original. A usa importes decimales y B unidades menores.

## 3. Diagnóstico y decisión

**[SPEC]**
Probar el flujo persistente con dobles dentro de Transfer. Mantener el acceso a los simuladores en Integration y conservar sin cambios la web, los módulos comunes, la infraestructura y los otros servicios.

**[?]**
Antes de conectar proveedores, presentar al responsable de Transfer cada brecha con evidencia, cambio mínimo, responsable e impacto si se posterga. Esperar su autorización. La demostración local no certifica aislamiento de titulares ni movimiento de fondos en los simuladores.

## 4. Historial de cambios

**[NOTE]**
0.1.0 · Análisis previo a la implementación. Sin cambios de código.
