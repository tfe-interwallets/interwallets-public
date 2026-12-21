# Resumen OE6

Generado: 2026-12-20T19:56:23.663376+00:00
Archivos fuente: 92 (CSV de humo excluidos)
Filas totales: 3384; celdas: 92; n esperado por celda: 30

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E1-normal | baseline | 3 | 30 | OK | 45.84 | 55.10 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | baseline | 3 | 30 | OK | 34.61 | 60.99 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | baseline | 3 | 30 | OK | 29.43 | 38.93 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 3 | 30 | OK | 32.82 | 51.88 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 3 | 30 | OK | 29.18 | 35.49 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 3 | 30 | OK | 28.11 | 49.78 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 3 | 30 | OK | 31.84 | 46.39 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 3 | 30 | OK | 27.44 | 52.50 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 3 | 30 | OK | 26.98 | 47.98 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 3 | 30 | OK | 32.84 | 47.68 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 3 | 30 | OK | 33.25 | 41.16 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 3 | 30 | OK | 28.49 | 44.77 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 3 | 30 | OK | 1540.83 | 1565.41 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 3 | 30 | OK | 1532.55 | 1541.80 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 3 | 30 | OK | 1531.36 | 1547.28 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 3 | 30 | OK | 1531.53 | 1546.47 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 3 | 30 | OK | 1540.12 | 1555.41 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 3 | 30 | OK | 1530.94 | 1548.65 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 3 | 30 | OK | 1529.80 | 1549.37 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 3 | 30 | OK | 1536.76 | 1560.11 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 3 | 30 | OK | 1528.59 | 1543.38 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 3 | 30 | OK | 1535.53 | 1548.06 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 3 | 30 | OK | 1535.03 | 1545.14 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 3 | 30 | OK | 1533.61 | 1547.20 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 3 | 30 | OK | 2035.76 | 2053.79 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 3 | 30 | OK | 2037.52 | 2060.59 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 3 | 30 | OK | 2030.72 | 2055.03 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 28.26 | 2041.84 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 39.05 | 2051.78 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 28.42 | 2038.97 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 31.70 | 2984.52 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 27.44 | 2986.10 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 26.88 | 2983.52 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 3 | 30 | OK | 3515.48 | 3539.22 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.93 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 3 | 30 | OK | 3515.76 | 3528.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.93 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 3 | 30 | OK | 3516.66 | 3532.00 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.93 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 3 | 30 | OK | 34.33 | 61.26 | 40.00 | 0.00 | 60.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 3 | 30 | OK | 29.77 | 38.18 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 3 | 30 | OK | 29.50 | 64.56 | 36.67 | 0.00 | 63.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 30.14 | 46.99 | 53.33 | 0.00 | 46.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 41.22 | 55.28 | 46.67 | 0.00 | 53.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 29.29 | 44.37 | 16.67 | 0.00 | 83.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 37.53 | 941.74 | 46.67 | 0.00 | 53.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 1.80 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 331.53 | 944.58 | 96.67 | 0.00 | 3.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 3.00 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 329.35 | 358.73 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.77 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 3 | 30 | OK | 336.36 | 948.14 | 93.33 | 0.00 | 6.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.97 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 3 | 30 | OK | 47.87 | 949.99 | 96.67 | 0.00 | 3.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.60 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 3 | 30 | OK | 333.18 | 949.58 | 93.33 | 0.00 | 6.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 3.13 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 3 | 30 | OK | 31.90 | 50.43 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 3 | 30 | OK | 29.65 | 45.59 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 3 | 30 | OK | 35.61 | 68.21 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 30.63 | 50.79 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 32.72 | 54.91 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 29.56 | 47.31 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 28.27 | 537.72 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 27.90 | 535.78 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 24.98 | 537.98 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 3 | 30 | OK | 939.98 | 960.00 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 3 | 30 | OK | 939.51 | 958.58 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 3 | 30 | OK | 936.95 | 954.67 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 43.83 | 43.83 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 35.15 | 35.15 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 27.28 | 27.28 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 28.01 | 28.01 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 34.75 | 34.75 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 102 | sondeos hasta completa | 26.38 | 47.22 | 0.98 | 0.00 | 99.02 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 104 | sondeos hasta completa | 24.90 | 42.02 | 0.96 | 0.00 | 99.04 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 104 | sondeos hasta completa | 22.91 | 45.66 | 0.96 | 0.00 | 99.04 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 26.53 | 41.01 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 104 | sondeos hasta completa | 24.77 | 41.25 | 0.96 | 0.00 | 99.04 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 97 | sondeos hasta completa | 29.62 | 49.72 | 1.03 | 0.00 | 98.97 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 100 | sondeos hasta completa | 24.84 | 32.07 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 100 | sondeos hasta completa | 22.43 | 42.38 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 100 | sondeos hasta completa | 23.77 | 35.97 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 100 | sondeos hasta completa | 24.57 | 38.26 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 30.89 | 30.89 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 31.20 | 31.20 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 24.80 | 24.80 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 26.52 | 26.52 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 30.59 | 30.59 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 3 | 30 | OK | 34.27 | 52.88 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 3 | 30 | OK | 31.65 | 39.03 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 3 | 30 | OK | 27.19 | 32.12 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 3 | 30 | OK | 32.60 | 47.29 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 3 | 30 | OK | 26.05 | 31.19 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 3 | 30 | OK | 26.05 | 40.01 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 31.76 | 55.92 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 32.13 | 51.96 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 27.98 | 31.92 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 30.58 | 54.80 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 25.59 | 39.24 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 28.45 | 44.44 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | 1 | 10 | 2.0 | 0 | 0 | 0.047 | 1 | SÍ |
| baseline | 2 | 1 | 10 | 2.1 | 0 | 0 | 0.039 | 1 | SÍ |
| baseline | 3 | 1 | 10 | 1.9 | 0 | 0 | 0.046 | 1 | SÍ |
| baseline | 4 | 1 | 10 | 1.9 | 0 | 0 | 0.031 | 1 | SÍ |
| baseline | 5 | 1 | 10 | 1.9 | 0 | 0 | 0.049 | 1 | SÍ |
| cb | 1 | 102 | 10 | 2.0 | 0 | 0 | 29.095 | 102 | SÍ |
| cb | 2 | 104 | 10 | 2.0 | 0 | 0 | 29.107 | 104 | SÍ |
| cb | 3 | 104 | 10 | 1.9 | 0 | 0 | 29.124 | 104 | SÍ |
| cb | 4 | 103 | 10 | 2.0 | 0 | 0 | 29.000 | 103 | SÍ |
| cb | 5 | 104 | 10 | 1.9 | 0 | 0 | 29.073 | 104 | SÍ |
| full | 1 | 97 | 10 | 3.8 | 0 | 0 | 27.901 | 97 | SÍ |
| full | 2 | 100 | 10 | 3.7 | 0 | 0 | 27.838 | 100 | SÍ |
| full | 3 | 100 | 10 | 3.7 | 0 | 0 | 27.983 | 100 | SÍ |
| full | 4 | 100 | 10 | 3.7 | 0 | 0 | 27.997 | 100 | SÍ |
| full | 5 | 100 | 10 | 3.7 | 0 | 0 | 28.023 | 100 | SÍ |
| retry | 1 | 1 | 10 | 11.0 | 0 | 0 | 0.044 | 1 | SÍ |
| retry | 2 | 1 | 10 | 11.1 | 0 | 0 | 0.034 | 1 | SÍ |
| retry | 3 | 1 | 10 | 11.0 | 0 | 0 | 0.027 | 1 | SÍ |
| retry | 4 | 1 | 10 | 11.0 | 0 | 0 | 0.030 | 1 | SÍ |
| retry | 5 | 1 | 10 | 11.0 | 0 | 0 | 0.034 | 1 | SÍ |

## Circuit breaker por celda (integration-service, Actuator)

Estado al final de cada celda y transiciones capturadas del buffer de eventos.

| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |
|---|---|---:|---|---|---|
| E1-normal | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E1-normal | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E1-normal | cb | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | cb | 2 | CLOSED |  | cb=200,events=200 |
| E1-normal | cb | 3 | CLOSED |  | cb=200,events=200 |
| E1-normal | full | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | full | 2 | CLOSED |  | cb=200,events=200 |
| E1-normal | full | 3 | CLOSED |  | cb=200,events=200 |
| E1-normal | retry | 1 | CLOSED |  | cb=200,events=200 |
| E1-normal | retry | 2 | CLOSED |  | cb=200,events=200 |
| E1-normal | retry | 3 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | cb | 2 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | cb | 3 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | full | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | full | 2 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | full | 3 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | retry | 2 | CLOSED |  | cb=200,events=200 |
| E2-lento-1500 | retry | 3 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-20T18:28:16.224946826Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 2 | OPEN | 2026-12-20T18:56:29.597287692Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 3 | OPEN | 2026-12-20T19:27:45.584144322Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-20T18:34:43.721171001Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 2 | OPEN | 2026-12-20T19:02:44.514636232Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 3 | OPEN | 2026-12-20T19:34:12.855949961Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | retry | 2 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | retry | 3 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 3 | OPEN | 2026-12-20T19:28:38.965908676Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | OPEN | 2026-12-20T18:35:42.991731728Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | full | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 3 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 3 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-20T18:29:28.790949680Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 2 | OPEN | 2026-12-20T18:57:23.396796530Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 3 | OPEN | 2026-12-20T19:29:01.213083504Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-20T18:36:36.484209169Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 2 | OPEN | 2026-12-20T19:04:36.648844744Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 3 | OPEN | 2026-12-20T19:36:07.950341768Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | retry | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | retry | 2 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | retry | 3 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 4 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 5 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-20T18:30:23.046222976Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 2 | HALF_OPEN | 2026-12-20T18:58:17.927854757Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 3 | HALF_OPEN | 2026-12-20T19:29:55.423177919Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 4 | HALF_OPEN | 2026-12-20T19:45:05.248851155Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 5 | HALF_OPEN | 2026-12-20T19:53:24.189209786Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-20T18:37:32.531743333Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 2 | HALF_OPEN | 2026-12-20T19:05:32.696527857Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 3 | HALF_OPEN | 2026-12-20T19:37:03.742709520Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 4 | HALF_OPEN | 2026-12-20T19:47:17.922899716Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 5 | HALF_OPEN | 2026-12-20T19:55:32.689006599Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | retry | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | retry | 2 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | retry | 3 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | retry | 4 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | retry | 5 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | full | 1 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | full | 2 | CLOSED |  | cb=200,events=200 |
| E7-datos-desactualizados | full | 3 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-20T18:38:16.831546392Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 2 | OPEN | 2026-12-20T19:06:16.461035741Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 3 | OPEN | 2026-12-20T19:37:47.394672304Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
