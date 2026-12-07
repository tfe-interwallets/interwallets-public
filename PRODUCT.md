# Producto de InterWallets
**Version 1.0.2** · InterWallets · 2026-12-07

<!-- impeccable:product-schema 1 -->

---

## AI READING INSTRUCTION

Leé `Platform` y los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## Platform

web

## Users

**[SPEC]**
- Personas en Argentina que usan varias billeteras virtuales y necesitan consultar sus saldos y movimientos desde un mismo lugar.
- En la evaluación del TFM, los participantes realizan esas tareas e interpretan el resultado de una transferencia con cuentas de prueba.

## Product Purpose

**[SPEC]**
- InterWallets es el prototipo académico del TFM que reúne consultas de saldos y movimientos de distintos proveedores y permite simular una transferencia entre cuentas propias.
- El TFM evalúa la corrección de las operaciones, la seguridad del prototipo (incluidos el control de acceso y el ciclo de vida del consentimiento), el comportamiento ante fallos parciales, la incorporación de otro proveedor simulado y la capacidad de los participantes para completar las tareas e interpretar sus resultados.

## Positioning

**[SPEC]**
- La interfaz común reúne información de proveedores con contratos distintos y conserva el origen y el significado de los datos. La persona elige un proveedor y autoriza a InterWallets a acceder a las cuentas que ese proveedor informa.

## Operating Context

**[SPEC]**
- La evaluación se realiza en un entorno controlado con proveedores ficticios, datos sintéticos y fallos reproducibles.
- El producto se delimita a ese entorno de prueba. Las integraciones con billeteras comerciales y la operación con dinero real quedan fuera del alcance del prototipo.

## Capabilities and Constraints

**[SPEC]**
- Vincular un proveedor de prueba mediante consentimiento específico y revocable. Si el proveedor informa varias cuentas, la persona puede distinguirlas y abrir «Ver movimientos» desde cada una para consultar su historial. Al revocar el permiso, se retira el acceso a todas las cuentas de ese proveedor.
- Consultar saldos y movimientos por cuenta y en una vista consolidada que identifica el proveedor y el estado de actualización. La vista suma importes comparables e indica si el resultado es parcial.
- Simular una transferencia entre cuentas de prueba del mismo titular y en la misma moneda, sin comisiones ni conversión de divisas. El usuario puede distinguir una transferencia completada, rechazada o pendiente de verificación.

**[NOTE]**
Estas son capacidades del alcance confirmado. La [web inicial](apps/web/app/page.tsx) presenta el prototipo y su descripción.

## Evidence on Hand

**[SPEC]**
- El objetivo, el alcance y los criterios de evaluación están documentados en los capítulos 3 y 4 de la Entrega 2 del TFM de InterWallets, revisada por el profesor (documento interno del equipo).
- El diseño se trabaja en `design/` con Pencil y su MCP. La [estructura del repositorio](docs/repository-structure.md) indica dónde ubicar vistas, biblioteca y recursos.

## Product Principles

**[SPEC]**
- Mantener visible el origen y la vigencia de los datos que se consolidan.
- Distinguir un saldo desconocido de un saldo cero y un resultado parcial de un total.
- Dar a cada usuario control sobre el acceso a sus cuentas vinculadas.
- Comunicar el estado de cada transferencia según el resultado observado en la simulación.

## Historial de cambios

**[NOTE]**
- 1.0.2 · Aclara el alcance de la autorización por proveedor y la consulta de movimientos por cuenta.
- 1.0.1 · Actualización de la referencia a la Entrega 2 revisada y precisión de los criterios de evaluación de seguridad.
- 1.0.0 · Registro inicial del contexto de producto confirmado para el prototipo académico.
