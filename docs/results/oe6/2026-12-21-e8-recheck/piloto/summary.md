# Resumen OE6

Generado: 2026-12-21T03:54:38.036879+00:00
Archivos fuente: 10 (CSV de humo excluidos)
Filas totales: 294; celdas: 10; n esperado por celda: 10

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E3-lento-2500 | cb | 1 | 10 | OK | 1043.40 | 2066.05 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 1 | 10 | OK | 42.16 | 3518.26 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.20 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 1 | 10 | OK | 52.30 | 100.40 | 20.00 | 0.00 | 80.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 1 | 10 | OK | 343.12 | 963.03 | 60.00 | 0.00 | 40.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.80 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 1 | 10 | OK | 48.55 | 79.98 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 1 | 10 | OK | 37.65 | 966.47 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 3 | 100.00 | SÍ |
| E6-recuperacion | cb | 1 | 99 | sondeos hasta completa | 36.14 | 58.10 | 1.01 | 0.00 | 98.99 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 1 | 95 | sondeos hasta completa | 32.18 | 47.84 | 1.05 | 0.00 | 98.95 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 1 | 10 | OK | 54.45 | 84.24 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 1 | 10 | OK | 39.44 | 52.22 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| cb | 1 | 99 | 10 | 2.1 | 0 | 0 | 28.950 | 99 | SÍ |
| full | 1 | 95 | 10 | 3.8 | 0 | 0 | 27.788 | 95 | SÍ |

## Circuit breaker por celda (integration-service, Actuator)

Estado al final de cada celda y transiciones capturadas del buffer de eventos.

| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |
|---|---|---:|---|---|---|
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-21T03:47:32.184719449Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-21T03:50:59.491664567Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | OPEN | 2026-12-21T03:51:24.861016285Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-21T03:48:44.000456457Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-21T03:52:14.333989362Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-21T03:49:33.682237052Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-21T03:53:05.168105745Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-21T03:53:22.965060842Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
