# Resumen OE6

Generado: 2026-12-18T17:30:39.910487+00:00
Archivos fuente: 9 (CSV de humo excluidos)
Filas totales: 251; celdas: 9; n esperado por celda: 30

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E1-normal | baseline | 1 | 30 | OK | 64.11 | 93.87 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 1 | 30 | OK | 60.22 | 99.30 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 1 | 30 | OK | 1561.52 | 1582.60 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 1 | 30 | OK | 2054.22 | 2072.38 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 1 | 30 | OK | 59.50 | 84.96 | 46.67 | 0.00 | 53.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 1 | 30 | OK | 64.76 | 81.43 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 1 | 1 | sondeos hasta completa | 102.34 | 102.34 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 1 | 30 | OK | 66.41 | 79.78 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 1 | 30 | OK | 62.21 | 76.93 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | 1 | 10 | 2.3 | 0 | 0 | 0.109 | 1 | SÍ |

## Circuit breaker por celda (integration-service, Actuator)

Estado al final de cada celda y transiciones capturadas del buffer de eventos.

| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |
|---|---|---:|---|---|---|
| E1-normal | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | retry | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | CLOSED |  | cb=200,events=200 |

## Cobertura de la corrida final

La matriz prevista contiene 92 celdas: 9 completas y 83 con menos repeticiones por el corte duro de 17:30 UTC.

| Estado | Escenario | Perfil | Rep |
|---|---|---|---:|
| no verificada | E2-lento-1500 | retry | 1 |
| no verificada | E3-lento-2500 | retry | 1 |
| no verificada | E4-transitorios-30 | retry | 1 |
| no verificada | E5-caida-sostenida | retry | 1 |
| no verificada | E6-recuperacion | retry | 1 |
| no verificada | E1-normal | cb | 1 |
| no verificada | E2-lento-1500 | cb | 1 |
| no verificada | E3-lento-2500 | cb | 1 |
| no verificada | E4-transitorios-30 | cb | 1 |
| no verificada | E5-caida-sostenida | cb | 1 |
| no verificada | E6-recuperacion | cb | 1 |
| no verificada | E1-normal | full | 1 |
| no verificada | E2-lento-1500 | full | 1 |
| no verificada | E3-lento-2500 | full | 1 |
| no verificada | E4-transitorios-30 | full | 1 |
| no verificada | E5-caida-sostenida | full | 1 |
| no verificada | E6-recuperacion | full | 1 |
| no verificada | E7-datos-desactualizados | full | 1 |
| no verificada | E8-respuesta-incompleta | full | 1 |
| no verificada | E1-normal | baseline | 2 |
| no verificada | E2-lento-1500 | baseline | 2 |
| no verificada | E3-lento-2500 | baseline | 2 |
| no verificada | E4-transitorios-30 | baseline | 2 |
| no verificada | E5-caida-sostenida | baseline | 2 |
| no verificada | E6-recuperacion | baseline | 2 |
| no verificada | E7-datos-desactualizados | baseline | 2 |
| no verificada | E8-respuesta-incompleta | baseline | 2 |
| no verificada | E1-normal | retry | 2 |
| no verificada | E2-lento-1500 | retry | 2 |
| no verificada | E3-lento-2500 | retry | 2 |
| no verificada | E4-transitorios-30 | retry | 2 |
| no verificada | E5-caida-sostenida | retry | 2 |
| no verificada | E6-recuperacion | retry | 2 |
| no verificada | E1-normal | cb | 2 |
| no verificada | E2-lento-1500 | cb | 2 |
| no verificada | E3-lento-2500 | cb | 2 |
| no verificada | E4-transitorios-30 | cb | 2 |
| no verificada | E5-caida-sostenida | cb | 2 |
| no verificada | E6-recuperacion | cb | 2 |
| no verificada | E1-normal | full | 2 |
| no verificada | E2-lento-1500 | full | 2 |
| no verificada | E3-lento-2500 | full | 2 |
| no verificada | E4-transitorios-30 | full | 2 |
| no verificada | E5-caida-sostenida | full | 2 |
| no verificada | E6-recuperacion | full | 2 |
| no verificada | E7-datos-desactualizados | full | 2 |
| no verificada | E8-respuesta-incompleta | full | 2 |
| no verificada | E1-normal | baseline | 3 |
| no verificada | E2-lento-1500 | baseline | 3 |
| no verificada | E3-lento-2500 | baseline | 3 |
| no verificada | E4-transitorios-30 | baseline | 3 |
| no verificada | E5-caida-sostenida | baseline | 3 |
| no verificada | E6-recuperacion | baseline | 3 |
| no verificada | E7-datos-desactualizados | baseline | 3 |
| no verificada | E8-respuesta-incompleta | baseline | 3 |
| no verificada | E1-normal | retry | 3 |
| no verificada | E2-lento-1500 | retry | 3 |
| no verificada | E3-lento-2500 | retry | 3 |
| no verificada | E4-transitorios-30 | retry | 3 |
| no verificada | E5-caida-sostenida | retry | 3 |
| no verificada | E6-recuperacion | retry | 3 |
| no verificada | E1-normal | cb | 3 |
| no verificada | E2-lento-1500 | cb | 3 |
| no verificada | E3-lento-2500 | cb | 3 |
| no verificada | E4-transitorios-30 | cb | 3 |
| no verificada | E5-caida-sostenida | cb | 3 |
| no verificada | E6-recuperacion | cb | 3 |
| no verificada | E1-normal | full | 3 |
| no verificada | E2-lento-1500 | full | 3 |
| no verificada | E3-lento-2500 | full | 3 |
| no verificada | E4-transitorios-30 | full | 3 |
| no verificada | E5-caida-sostenida | full | 3 |
| no verificada | E6-recuperacion | full | 3 |
| no verificada | E7-datos-desactualizados | full | 3 |
| no verificada | E8-respuesta-incompleta | full | 3 |
| no verificada | E6-recuperacion | baseline | 4 |
| no verificada | E6-recuperacion | retry | 4 |
| no verificada | E6-recuperacion | cb | 4 |
| no verificada | E6-recuperacion | full | 4 |
| no verificada | E6-recuperacion | baseline | 5 |
| no verificada | E6-recuperacion | retry | 5 |
| no verificada | E6-recuperacion | cb | 5 |
| no verificada | E6-recuperacion | full | 5 |

## Ventanas temporales por repetici?n

| Repeticion | Inicio UTC | Fin UTC | Estado | Celdas completas |
|---:|---|---|---|---:|
| 1 | 2026-12-18T17:19:55Z | 2026-12-18T17:30:33Z | parcial por corte | 9 |
| 2 | - | - | no iniciada | 0 |
| 3 | - | - | no iniciada | 0 |
| E6 r4 | - | - | no iniciada | 0 |
| E6 r5 | - | - | no iniciada | 0 |

