# Resumen OE6

Generado: 2026-12-18T17:18:36.793025+00:00
Archivos fuente: 12 (CSV de humo excluidos)
Filas totales: 301; celdas: 12; n esperado por celda: 10

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E3-lento-2500 | baseline | 1 | 10 | OK | 2063.99 | 2083.46 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 1 | 10 | OK | 1067.58 | 2078.11 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 1 | 10 | OK | 79.00 | 3545.40 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.20 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 1 | 10 | OK | 3535.83 | 3543.62 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.80 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 1 | 10 | OK | 77.69 | 116.57 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 1 | 10 | OK | 89.38 | 148.61 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 1 | 10 | OK | 75.34 | 991.88 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 1 | 10 | OK | 981.29 | 1012.19 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E6-recuperacion | baseline | 1 | 1 | sondeos hasta completa | 58.97 | 58.97 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 1 | 92 | sondeos hasta completa | 56.97 | 75.05 | 1.09 | 0.00 | 98.91 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 1 | 87 | sondeos hasta completa | 54.94 | 81.83 | 1.15 | 0.00 | 98.85 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 1 | 1 | sondeos hasta completa | 51.73 | 51.73 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | 1 | 10 | 2.4 | 0 | 0 | 0.074 | 1 | SÍ |
| cb | 1 | 92 | 10 | 2.4 | 0 | 0 | 28.826 | 92 | SÍ |
| full | 1 | 87 | 10 | 4.1 | 0 | 0 | 27.508 | 87 | SÍ |
| retry | 1 | 1 | 10 | 11.5 | 0 | 0 | 0.058 | 1 | SÍ |

## Circuit breaker por celda (integration-service, Actuator)

Estado al final de cada celda y transiciones capturadas del buffer de eventos.

| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |
|---|---|---:|---|---|---|
| E3-lento-2500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-18T17:15:07.509238283Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-18T17:17:10.881756202Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-18T17:16:27.147793514Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-18T17:18:26.517711505Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | retry | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-18T17:06:58.763331681Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-18T17:08:04.851708775Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | retry | 1 | CLOSED |  | cb=200,events=200 |
