# Resumen OE6

Generado: 2026-12-21T04:38:41.713916+00:00
Archivos fuente: 34 (CSV de humo excluidos)
Filas totales: 1819; celdas: 34; n esperado por celda: 30

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E3-lento-2500 | cb | 3 | 30 | OK | 37.20 | 2043.24 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 30.95 | 2047.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 33.59 | 2045.72 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 39.48 | 2988.46 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 30.23 | 2994.25 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 36.88 | 2990.75 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 33.84 | 62.86 | 60.00 | 0.00 | 40.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 37.09 | 73.40 | 46.67 | 0.00 | 53.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 32.83 | 76.40 | 30.00 | 0.00 | 70.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.67 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 40.62 | 949.60 | 93.33 | 0.00 | 6.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.87 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 333.53 | 952.30 | 86.67 | 0.00 | 13.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.87 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 40.63 | 950.21 | 33.33 | 0.00 | 66.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.27 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 31.41 | 54.35 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 33.66 | 71.49 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 30.52 | 54.50 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 37.53 | 545.64 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 35.58 | 552.21 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 36.48 | 557.02 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 100 | sondeos hasta completa | 26.29 | 45.10 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 101 | sondeos hasta completa | 30.41 | 52.60 | 0.99 | 0.00 | 99.01 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 28.56 | 42.89 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 26.29 | 44.42 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 28.22 | 42.68 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 97 | sondeos hasta completa | 30.91 | 44.81 | 1.03 | 0.00 | 98.97 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 99 | sondeos hasta completa | 28.19 | 41.52 | 1.01 | 0.00 | 98.99 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 97 | sondeos hasta completa | 32.53 | 48.99 | 1.03 | 0.00 | 98.97 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 97 | sondeos hasta completa | 31.07 | 47.90 | 1.03 | 0.00 | 98.97 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 99 | sondeos hasta completa | 28.16 | 41.87 | 1.01 | 0.00 | 98.99 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 33.38 | 53.75 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 35.66 | 52.59 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 33.16 | 51.66 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 34.05 | 46.64 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 32.00 | 47.70 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 31.02 | 51.06 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| cb | 1 | 100 | 10 | 2.1 | 0 | 0 | 28.860 | 100 | SÍ |
| cb | 2 | 101 | 10 | 2.1 | 0 | 0 | 29.123 | 101 | SÍ |
| cb | 3 | 103 | 10 | 2.0 | 0 | 0 | 29.036 | 103 | SÍ |
| cb | 4 | 103 | 10 | 1.9 | 0 | 0 | 29.104 | 103 | SÍ |
| cb | 5 | 103 | 10 | 2.0 | 0 | 0 | 28.970 | 103 | SÍ |
| full | 1 | 97 | 10 | 3.9 | 0 | 0 | 27.791 | 97 | SÍ |
| full | 2 | 99 | 10 | 3.8 | 0 | 0 | 27.972 | 99 | SÍ |
| full | 3 | 97 | 10 | 3.8 | 0 | 0 | 27.874 | 97 | SÍ |
| full | 4 | 97 | 10 | 3.9 | 0 | 0 | 27.778 | 97 | SÍ |
| full | 5 | 99 | 10 | 3.7 | 0 | 0 | 27.893 | 99 | SÍ |

## Circuit breaker por celda (integration-service, Actuator)

Estado al final de cada celda y transiciones capturadas del buffer de eventos.

| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |
|---|---|---:|---|---|---|
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-21T03:57:37.258392796Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 2 | OPEN | 2026-12-21T04:07:11.538865532Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 3 | OPEN | 2026-12-21T04:20:14.543596903Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-21T04:01:25.519595726Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 2 | OPEN | 2026-12-21T04:12:43.829852273Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 3 | OPEN | 2026-12-21T04:25:43.807809508Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 3 | OPEN | 2026-12-21T04:21:19.735952668Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 3 | OPEN | 2026-12-21T04:26:50.911346105Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-21T03:58:26.934104203Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 2 | OPEN | 2026-12-21T04:09:14.491044718Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 3 | OPEN | 2026-12-21T04:22:14.413160669Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-21T04:02:28.141356179Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 2 | OPEN | 2026-12-21T04:14:18.548731157Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 3 | OPEN | 2026-12-21T04:27:46.232120366Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-21T03:59:57.990425447Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 2 | HALF_OPEN | 2026-12-21T04:10:45.790045223Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 3 | HALF_OPEN | 2026-12-21T04:23:45.513030386Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 4 | HALF_OPEN | 2026-12-21T04:32:36.546617657Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 5 | HALF_OPEN | 2026-12-21T04:36:23.015085767Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-21T04:03:28.436624237Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 2 | HALF_OPEN | 2026-12-21T04:15:46.288062386Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 3 | HALF_OPEN | 2026-12-21T04:29:16.886855113Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 4 | HALF_OPEN | 2026-12-21T04:34:31.510225522Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 5 | HALF_OPEN | 2026-12-21T04:38:35.209305337Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-21T04:03:48.787279360Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 2 | OPEN | 2026-12-21T04:16:43.274873212Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 3 | OPEN | 2026-12-21T04:30:13.862689133Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
