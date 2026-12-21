# Resumen OE6

Generado: 2026-12-21T01:20:23.644403+00:00
Archivos fuente: 28 (CSV de humo excluidos)
Filas totales: 474; celdas: 28; n esperado por celda: 10

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E1-normal | baseline | 1 | 10 | OK | 58.38 | 75.18 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 1 | 10 | OK | 42.10 | 63.87 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 1 | 10 | OK | 49.14 | 56.08 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 1 | 10 | OK | 45.73 | 74.52 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 1 | 10 | OK | 1550.47 | 1564.23 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 1 | 10 | OK | 1537.66 | 1556.36 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 1 | 10 | OK | 1540.42 | 1568.89 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 1 | 10 | OK | 1546.67 | 1566.49 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 1 | 10 | OK | 2051.35 | 2080.15 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 1 | 10 | OK | 1037.06 | 2066.81 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 1 | 10 | OK | 62.99 | 3517.55 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.20 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 1 | 10 | OK | 3518.71 | 3523.51 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.80 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 1 | 10 | OK | 44.80 | 75.38 | 10.00 | 0.00 | 90.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 1 | 10 | OK | 43.78 | 58.28 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 1 | 10 | OK | 39.54 | 970.23 | 10.00 | 0.00 | 90.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.30 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 1 | 10 | OK | 354.31 | 377.24 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.70 | 2 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 1 | 10 | OK | 43.80 | 77.29 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 1 | 10 | OK | 52.52 | 71.41 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 1 | 10 | OK | 35.43 | 955.92 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 1 | 10 | OK | 950.05 | 980.95 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E6-recuperacion | baseline | 1 | 1 | sondeos hasta completa | 85.25 | 85.25 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 1 | 99 | sondeos hasta completa | 30.72 | 58.48 | 1.01 | 0.00 | 98.99 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 1 | 93 | sondeos hasta completa | 36.97 | 59.20 | 1.08 | 0.00 | 98.92 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 1 | 1 | sondeos hasta completa | 45.58 | 45.58 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 1 | 10 | OK | 43.22 | 71.41 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 1 | 10 | OK | 33.71 | 60.68 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 1 | 10 | OK | 50.21 | 82.84 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 1 | 10 | OK | 41.47 | 69.90 | 0.00 | 0.00 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | 1 | 10 | 2.2 | 0 | 0 | 0.089 | 1 | SÍ |
| cb | 1 | 99 | 10 | 2.0 | 0 | 0 | 28.954 | 99 | SÍ |
| full | 1 | 93 | 10 | 4.2 | 0 | 0 | 27.412 | 93 | SÍ |
| retry | 1 | 1 | 10 | 11.1 | 0 | 0 | 0.061 | 1 | SÍ |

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
| E3-lento-2500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-21T01:10:25.675904762Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-21T01:16:39.666373164Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | OPEN | 2026-12-21T01:17:06.143107269Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-21T01:11:49.173171673Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-21T01:17:26.244220658Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | retry | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-21T01:13:29.517576571Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-21T01:18:17.282736720Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | retry | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | full | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-21T01:18:54.191670518Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
