# Análisis — Front, simuladores y especificación antes de conectar lecturas reales
**Version 1.4.0** · InterWallets · 2026-12-12

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como el estado verificado y lo que exige la especificación. Leé `[BUG]` como brechas entre el código y los requisitos. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como decisión pendiente del equipo. Base: código del repositorio al 2026-12-12 y [especificación 01–09](../../specification/README.md).

---

## 1. Contexto

**[NOTE]**
- El próximo corte conecta query-service e integration-service (solo lecturas) para que Saldos y Movimientos muestren datos reales de los simuladores, encadenados con consent-service.
- Al cruzar los contratos aparece una brecha entre lo que consume el front, lo que devuelven los simuladores y lo que exige la especificación. Este documento la describe para decidir el enfoque antes de planificar.
- Corrige el plan [integration-3-real-provider-reads](integration-3-real-provider-reads.md) §10: el saldo semilla de sim-a A-0001 es 1250.75 ARS, no 58400.00. Los seeds de los simuladores no están alineados con los fixtures del front.

## 2. El front hoy

**[SPEC]**
- Catálogo fijo en código: `movementWallets` en `apps/web/lib/movements/demo-movements.ts` (proveedores `sauce`, `junco`, `ceibo`; cuentas `sauce-main`, `junco-main`, `junco-savings`, `ceibo-main`) y `balanceWallets = ["Sauce","Junco","Ceibo"]` en `apps/web/lib/balances/demo-balances.ts`. Los tipos `MovementWalletId`, `MovementAccountId`, `BalanceWallet` y `WalletProviderId` se derivan de ahí y se usan en 15 archivos (Saldos, Movimientos, Transferencias, Billeteras, guía rápida).
- Hay lógica atada a un proveedor por nombre: `ceiboRecovered` en `balances-view.tsx` y `balance-summary.tsx`.
- Contratos que recibe de query-service:

```text
Saldos:      { time, wallets: { Sauce: {cents, time} | null, Junco: ..., Ceibo: ... } }
Movimientos: { id, title, kind, account, destination?, occurredAt, status, cents }
```

- **No llega moneda.** Se asume ARS: texto fijo «Pesos argentinos (ARS)» en `balance-summary.tsx` y `currency: "ARS"` en `movement-display.tsx`.
- **No llega tipo de saldo** (disponible / contable).
- **Un solo total:** `summarizeBalances` suma todos los saldos presentes; «completa» = 3 de 3.

**[NOTE]**
Lo que ya está bien resuelto y se conserva:
- Proveedor sin respuesta = `null`, nunca 0 (RF-18).
- Badge «Parcial» / «Completa» y «N de M billeteras incluidas» (RF-18, RNF-13).
- Estados de proveedor sin respuesta, reintento y recuperación (RF-17, RF-44).
- Estados de transferencia completada / rechazada / pendiente (RF-24, RF-44).

## 3. Los simuladores hoy

**[SPEC]**
| | sim-a | sim-b | sim-c |
|---|---|---|---|
| Cuentas (seed) | A-0001 ARS, A-0002 USD | B10001 USD, B10002 EUR | 10001 EUR, 10002 ARS |
| Tipo de saldo | Disponible | Contable (`LEDGER`) | Disponible |
| Importe | String decimal (`"1250.7500"`) | Unidades menores (`ledger_minor`) | Centavos (`saldo_centavos`) |
| Fechas | ISO-8601 | Epoch en ms | Fecha (`dd/MM/yyyy`) |
| Paginación | Offset | Cursor (`next_cursor`) | — |
| Campos | Inglés | Inglés abreviado | Español |
| Fecha de actualización del saldo | 2026-02-01 | 2026-01-01 | 2026-02-01 |

Desde el 2026-12-12, sim-a y sim-b fechan sus semillas relativas a la carga (`now() - 5 min`), conservando las distancias de esta tabla. sim-c sigue con fechas fijas hasta OE7. Ver el [análisis de brechas](integration-3-requirements-gap-analysis.md#7-cierre-del-incremento-1) §7.3.

**[NOTE]**
- Titulares: `customer-1`, `customer-2`, `cliente-3`. Todavía no hay correspondencia entre un usuario de Keycloak y un titular de simulador.
- Con cualquier umbral de «dato antiguo» (RF-16, D-03), las fechas semilla de 2026 aparecerán como antiguas. Hay que fijar el umbral o actualizar las fechas al reiniciar (`resetData`).

## 4. Lo que exige la documentación

**[SPEC]**
| Requisito | Qué exige |
|---|---|
| RF-37 | Simuladores con diferencias explícitas: campos, ids, formatos temporales, estados, paginación, capacidades. |
| RF-09, RF-11 | Cada saldo y movimiento indica proveedor, importe, **moneda**, (tipo de saldo) y fecha. |
| RF-34, RNF-11 | El modelo común preserva diferencias como saldo disponible vs. contable; la consolidación conserva tipo, moneda, fecha y proveedor. |
| RF-10 | El total suma solo importes de la **misma moneda y el mismo tipo de saldo**, conservando la procedencia. |
| RF-36, RNF-25 | Agregar un proveedor añadiendo adaptador, contratos y configuración, **sin modificar reglas comunes ni funciones ya integradas**. |
| OE7, 08 §4 | Se registran los cambios en adaptadores, contratos, servicios, **interfaz**, configuración y pruebas, distinguiendo ampliaciones de configuración de cambios en reglas comunes. |
| 01 §4, RF-38 | Los datos sintéticos los define el equipo. La especificación no fija cuántas monedas usar. |
| B-22 (09) | Para que OE7 sea válido, la versión de referencia tiene dos proveedores y el tercero se agrega después. |

## 5. Diagnóstico

**[BUG]**
| # | Brecha | Requisitos |
|---|---|---|
| F-01 | El contrato del front no tiene moneda ni tipo de saldo: los asume | RF-09, RF-11, RF-34, RNF-11 |
| F-02 | El total suma todo sin agrupar por moneda y tipo. Hoy es correcto solo porque los datos demo son todos ARS disponible | RF-10 |
| F-03 | Catálogo de proveedores y cuentas fijo en tipos TypeScript y lógica atada a Ceibo por nombre | RF-36, RNF-25, OE7 |
| F-04 | El tercer proveedor (Ceibo) ya está en la UI antes de la extensión, lo que contamina la versión de referencia de OE7 | B-22, OE7 |

**[NOTE]**
Estado al 2026-12-12, después del build de la opción C:
- **F-01 y F-02:** resueltas con el contrato v2 (moneda, tipo de saldo, totales por moneda y tipo).
- **F-03:** resuelta en Billeteras, Saldos y Movimientos. Transferencias sigue con el catálogo legacy (OE8).
- **F-04:** sim-c comentado con `[OE7-EXTENSION]` en consent y en el front, pero Ceibo sigue visible en Transferencias.

**[NOTE]**
Los simuladores **no** tienen un error: varias monedas y saldo `LEDGER` son una forma válida de cumplir RF-37. Si todos los seeds fueran ARS disponible, el front se vería bien pero seguiría incumpliendo F-01 y F-03. Los datos variados destapan la brecha, no la causan.

## 6. Opciones

Son dos decisiones separadas:

| Eje | Opciones |
|---|---|
| **Código**: de dónde saca el front la lista de proveedores | Dinámico (A y B): la manda el backend · Catálogo como configuración (C): un archivo del front |
| **Datos**: seeds de los simuladores | Como están (A y C): ARS, USD, EUR y LEDGER · Simplificados (B): casi todo ARS |

A y B solo se diferencian en el eje de datos; A y C, en el eje de código.

**[SPEC]**
Lo que es igual en las tres opciones:

- **Back:** integration-service con lecturas reales de sim-a; query-service con clientes reales hacia consent (`/internal/consent/accounts`) e integration; contrato nuevo con saldo por cuenta (proveedor, moneda, tipo y `updatedAt`) y totales por moneda y tipo.
- **Front, Billeteras:** migrar del mock (`/api/consents/wallets`) al API real (`/api/consent/providers`). Manejar los estados `not_linked`, `linked`, `expired` y `revoked`; «reactivar» pasa a ser «vincular de nuevo».
- **Front, Saldos y Movimientos:** mostrar moneda y tipo de saldo, totalizar por grupo y formatear cada importe con su moneda.
- **Transferencias:** queda como está (demo, con el catálogo Sauce/Junco/Ceibo y el mock de transfer-service). Se desacopla cuando se haga transfer-service real.
- **Deploy:** Billeteras usa consent real; Saldos y Movimientos pasan por query → consent + integration → simuladores. Vincular o revocar cambia lo que muestran; un simulador caído se muestra como parcial.

**Opciones en detalle**

| | A — Front dinámico + seeds como están | B — Front dinámico + seeds simplificados | C — Catálogo como configuración + seeds como están |
|---|---|---|---|
| Código del front | Lista de proveedores dinámica (consent); color por posición | Igual que A | Archivo de configuración con el color por proveedor; el nombre visible viene del backend |
| Datos | Sin trabajo; prueba el caso más exigente (3 monedas y LEDGER) | Migración `V3__` en cada simulador para dejar casi todo en ARS | Sin trabajo |
| Trabajo en el front | Alto | Alto | Medio |
| Trabajo en el back | Igual | Igual + seeds (3 migraciones y tests de simuladores) | Igual |
| RF-09/10/11/34 | ✅ | ✅ | ✅ |
| RF-36 / OE7 | ✅ sin cambios | ✅ sin cambios | ⚠️ una fila de configuración |
| Velocidad | La más lenta | Un poco más lenta que A | La más rápida |
| Se puede mejorar después | — | Vuelta a A con una migración | Pasar a A cambiando la fuente del catálogo |

**[SPEC]**
Decisión (2026-12-12): **opción C con seeds como están**. El nombre visible de cada proveedor es el que devuelve el backend; la configuración del front solo define el color (con un color neutro para proveedores desconocidos). sim-c queda fuera hasta la extensión de OE7. Plan: [integration-3-full-plan](integration-3-full-plan.md).

## 7. Recomendación: C

**[SPEC]**
- **C es la que menos trabajo pide en el front.** Back y deploy son idénticos en A, B y C.
- **Cumple RF-09/10/11/34 y deja RF-36 defendible:** sumar un proveedor es una fila de configuración (id, nombre visible y color), sin tipos literales ni lógica por nombre.
- **No cierra la puerta a A:** cuando se haga transfer-service, o antes de OE7, se cambia la fuente del catálogo (archivo → API de consent) sin tocar los componentes.
- D queda descartada porque incumple RF-09, RF-10, RF-11 y RF-34.

**[NOTE]**
Consecuencias de C:
- Registrar en OE7 que agregar un proveedor es una ampliación de configuración (RNF-25 admite cambios acotados en configuración).
- Ceibo ya aparece en la UI antes de la extensión (F-04). Para la versión de referencia (B-22) hay que quitar sim-c del catálogo y agregarlo en la extensión.
- Para que C siga siendo configuración, hay que quitar los tipos literales de las pantallas de este corte y la lógica `ceiboRecovered`, que pasa a ser genérica («proveedor X respondió»).

## 8. Orden propuesto (con C)

**[SPEC]**
1. **Contrato:** definir tipos y documentación del contrato nuevo (saldos por cuenta con proveedor, moneda, tipo y `updatedAt`; totales por moneda y tipo; proveedores y cuentas).
2. **Front con mock:** ajustar el front al contrato nuevo, alimentado por el mock de query-service actualizado a la forma nueva con fixtures de varias monedas. Se verifica el front sin depender de integration-service.
3. **Back real:** lecturas de sim-a en integration-service, clientes reales en query-service y migración de Billeteras al API persistente de consent-service. El contrato no cambia.
4. **Extensión:** sim-b → etiqueta de versión de referencia en git → sim-c, registrando el diff para OE7.

Los mocks y escenarios no se borran: quedan comentados o detrás de un flag con los marcadores del repo (`⚠️ MOCK`, `[ESCENARIO-DESACTIVADO]`, `[MOCK-DEMO-INACTIVO]`).

## 9. Prerrequisitos

**[NOTE]**
- Resuelto: los marcadores de conflicto de merge que había en consent-service ya no están (verificado el 2026-12-12 sobre el commit 89d0a14).

**[NOTE]**
- Resuelto en la Fase 3: `QueryController.accounts` usa el `sub` como `String`, igual que consent-service.

## 10. Historial de cambios

**[NOTE]**
- 1.4.0 · Estado de F-01 a F-04 después del build; prerrequisito del `sub` resuelto; enlaces al plan completo.
- 1.3.0 · Nota: fechas de semillas relativas desde el cierre del incremento 1.
- 1.2.0 · Decisión: opción C con seeds como están, nombres del backend y sim-c fuera hasta OE7; conflictos de consent resueltos.
- 1.1.0 · Opciones A, B y C separadas en dos ejes (código y datos); lo común a las tres; recomendación C con seeds como están. D descartada.
- 1.0.0 · Análisis inicial: estado del front, simuladores y especificación; opciones A–D y orden propuesto.
