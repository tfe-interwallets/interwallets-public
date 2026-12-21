# Resumen OE6

Generado: 2026-12-20T01:42:17.933690+00:00
Archivos fuente: 28 (CSV de humo excluidos)
Filas totales: 480; celdas: 28; n esperado por celda: 10

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E1-normal | baseline | 1 | 10 | OK | 53.95 | 71.89 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 1 | 10 | OK | 37.01 | 46.47 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 1 | 10 | OK | 42.80 | 72.13 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 1 | 10 | OK | 48.67 | 68.94 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 1 | 10 | OK | 1554.10 | 1589.55 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 1 | 10 | OK | 1544.42 | 1559.67 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 1 | 10 | OK | 1544.18 | 1576.51 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 1 | 10 | OK | 1550.21 | 1572.46 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 1 | 10 | OK | 2066.62 | 2072.05 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 1 | 10 | OK | 1073.22 | 2062.14 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 1 | 10 | OK | 51.31 | 3520.02 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.20 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 1 | 10 | OK | 3520.79 | 3545.15 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.80 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 1 | 10 | OK | 49.05 | 82.42 | 70.00 | 0.00 | 30.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 1 | 10 | OK | 54.32 | 83.47 | 90.00 | 0.00 | 10.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 1 | 10 | OK | 357.93 | 984.20 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 3.30 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 1 | 10 | OK | 654.01 | 988.04 | 90.00 | 0.00 | 10.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 3.20 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 1 | 10 | OK | 52.57 | 68.21 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 1 | 10 | OK | 54.53 | 73.78 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 1 | 10 | OK | 36.31 | 957.84 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 1 | 10 | OK | 965.92 | 989.07 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E6-recuperacion | baseline | 1 | 1 | sondeos hasta completa | 46.41 | 46.41 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 1 | 100 | sondeos hasta completa | 31.98 | 47.52 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 1 | 98 | sondeos hasta completa | 30.55 | 37.02 | 1.02 | 0.00 | 98.98 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 1 | 1 | sondeos hasta completa | 44.16 | 44.16 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 1 | 10 | OK | 45.95 | 70.93 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 1 | 10 | OK | 36.21 | 43.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 1 | 10 | OK | 41.80 | 70.52 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 1 | 10 | OK | 38.02 | 56.38 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | 1 | 10 | 2.1 | 0 | 0 | 0.075 | 1 | SÍ |
| cb | 1 | 100 | 10 | 2.1 | 0 | 0 | 28.974 | 100 | SÍ |
| full | 1 | 98 | 10 | 3.8 | 0 | 0 | 27.868 | 98 | SÍ |
| retry | 1 | 1 | 10 | 11.2 | 0 | 0 | 0.048 | 1 | SÍ |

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
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-20T01:30:06.225614281Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-20T01:35:31.071071616Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-20T01:30:50.848780455Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-20T01:36:22.557188684Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | retry | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-20T01:32:16.406060993Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-20T01:37:49.568433145Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | retry | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | full | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-20T01:39:48.046196175Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
