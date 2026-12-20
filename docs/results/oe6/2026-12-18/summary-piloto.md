# Resumen OE6

Generado: 2026-12-18T13:07:01.214148+00:00
Archivos fuente: 28 (CSV de humo excluidos)
Filas totales: 320; celdas: 28; n esperado por celda: 10

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E1-normal | baseline | 1 | 10 | OK | 72.72 | 84.30 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 1 | 10 | OK | 68.67 | 97.29 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 1 | 10 | OK | 71.93 | 85.44 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 1 | 10 | OK | 64.91 | 83.93 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 1 | 10 | OK | 1560.14 | 1565.92 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 1 | 10 | OK | 1565.67 | 1579.60 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 1 | 10 | OK | 1552.19 | 1565.29 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 1 | 10 | OK | 1561.55 | 1578.03 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 1 | 10 | OK | 1063.74 | 2076.06 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 1 | 10 | OK | 68.61 | 73.59 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E3-lento-2500 | full | 1 | 10 | OK | 66.06 | 84.41 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E3-lento-2500 | retry | 1 | 10 | OK | 76.06 | 107.44 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 1 | 10 | OK | 65.22 | 81.59 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 1 | 10 | OK | 67.78 | 81.22 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 1 | 10 | OK | 86.17 | 715.39 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.60 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 1 | 10 | OK | 69.82 | 386.59 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.40 | 2 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 1 | 10 | OK | 72.23 | 82.01 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 1 | 10 | OK | 61.50 | 69.91 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E5-caida-sostenida | full | 1 | 10 | OK | 63.28 | 89.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 1 | 10 | OK | 63.17 | 79.49 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E6-recuperacion | baseline | 1 | 10 | OK | 58.53 | 76.28 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E6-recuperacion | cb | 1 | 10 | OK | 57.64 | 69.52 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E6-recuperacion | full | 1 | 10 | OK | 65.69 | 107.22 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E6-recuperacion | retry | 1 | 10 | OK | 54.40 | 71.52 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 1 | 10 | OK | 67.98 | 78.27 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 1 | 10 | OK | 66.32 | 87.28 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 1 | 10 | OK | 70.50 | 80.87 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 1 | 10 | OK | 67.74 | 73.68 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.00 | 0 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | OK | 10 | 2.3 | 0 | 0 |  |  | SÍ |
| cb | 1 | OK | 10 | 2.2 | 0 | 0 |  |  | SÍ |
| full | 1 | OK | 10 | 2.3 | 0 | 0 |  |  | SÍ |
| retry | 1 | OK | 10 | 2.4 | 0 | 0 |  |  | SÍ |

## Circuit breaker por celda (integration-service, Actuator)

Estado al final de cada celda y transiciones capturadas del buffer de eventos.

| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |
|---|---|---:|---|---|---|
| E1-normal | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | cb | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | full | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | retry | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | full | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | baseline | 1 | OPEN | 2026-12-18T12:37:46.241939982Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-18T12:53:01.750230142Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-18T12:58:40.104451320Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | retry | 1 | OPEN | 2026-12-18T12:47:07.581460163Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | OPEN | 2026-12-18T12:39:56.852456886Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-18T12:54:44.709482046Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-18T13:00:55.306012784Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | retry | 1 | OPEN | 2026-12-18T12:49:26.851350821Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | OPEN | 2026-12-18T12:40:57.268947915Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 1 | OPEN | 2026-12-18T12:55:54.761241012Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | OPEN | 2026-12-18T13:01:54.452962998Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E6-recuperacion | retry | 1 | OPEN | 2026-12-18T12:50:27.495818114Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | full | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | OPEN | 2026-12-18T12:43:26.660667293Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-18T13:03:54.761096866Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
