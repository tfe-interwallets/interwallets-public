# Resumen OE6

Generado: 2026-12-21T03:05:47.430513+00:00
Archivos fuente: 92 (CSV de humo excluidos)
Filas totales: 3374; celdas: 92; n esperado por celda: 30

> 429 se reporta aparte y **no** cuenta como falla del proveedor. Cualquier celda con 429 > 0 queda marcada inválida. 401 se reporta como error de harness y también invalida la celda. En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.

## Resultados por escenario y perfil

| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | % completa | % completa_dato_antiguo | % parcial | % fallida | % incorrecta | % rate_limited | % harness_error | % 429 | % 401 (harness) | % filas con stale | max stale | intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| E1-normal | baseline | 3 | 30 | OK | 39.97 | 69.08 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | baseline | 3 | 30 | OK | 36.56 | 52.65 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | baseline | 3 | 30 | OK | 27.16 | 46.47 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 3 | 30 | OK | 30.82 | 54.63 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 3 | 30 | OK | 29.39 | 53.76 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | cb | 3 | 30 | OK | 26.16 | 40.19 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 3 | 30 | OK | 34.60 | 54.46 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 3 | 30 | OK | 27.35 | 49.49 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | full | 3 | 30 | OK | 26.72 | 47.32 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 3 | 30 | OK | 28.38 | 49.44 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 3 | 30 | OK | 28.30 | 49.21 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E1-normal | retry | 3 | 30 | OK | 28.96 | 45.71 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 3 | 30 | OK | 1535.72 | 1561.02 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 3 | 30 | OK | 1530.23 | 1552.02 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | baseline | 3 | 30 | OK | 1531.40 | 1547.83 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 3 | 30 | OK | 1542.74 | 1554.23 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 3 | 30 | OK | 1537.17 | 1550.26 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | cb | 3 | 30 | OK | 1532.44 | 1548.57 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 3 | 30 | OK | 1530.05 | 1569.97 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 3 | 30 | OK | 1529.55 | 1547.51 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | full | 3 | 30 | OK | 1539.09 | 1575.24 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 3 | 30 | OK | 1531.93 | 1559.99 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 3 | 30 | OK | 1531.84 | 1549.16 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E2-lento-1500 | retry | 3 | 30 | OK | 1528.81 | 1547.37 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 3 | 30 | OK | 2027.98 | 2045.83 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 3 | 30 | OK | 2037.36 | 2055.79 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | baseline | 3 | 30 | OK | 2027.22 | 2052.46 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 30.24 | 2048.07 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 38.40 | 2038.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | cb | 3 | 30 | OK | 29.77 | 2031.47 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 35.59 | 2981.24 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 35.91 | 2989.20 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | full | 3 | 30 | OK | 34.17 | 2991.33 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.40 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 3 | 30 | OK | 3515.72 | 3537.78 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.93 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 3 | 30 | OK | 3517.51 | 3534.45 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.93 | 3 | 100.00 | SÍ |
| E3-lento-2500 | retry | 3 | 30 | OK | 3514.03 | 3532.21 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 5.93 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 3 | 30 | OK | 33.48 | 56.72 | 46.67 | 0.00 | 53.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 3 | 30 | OK | 29.06 | 48.10 | 43.33 | 0.00 | 56.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | baseline | 3 | 30 | OK | 31.39 | 49.77 | 40.00 | 0.00 | 60.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 30.38 | 54.67 | 53.33 | 0.00 | 46.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 31.89 | 49.73 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | cb | 3 | 30 | OK | 27.77 | 42.01 | 50.00 | 0.00 | 50.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 30.32 | 955.46 | 10.00 | 0.00 | 90.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.57 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 38.23 | 946.27 | 96.67 | 0.00 | 3.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.70 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | full | 3 | 30 | OK | 199.89 | 941.56 | 83.33 | 0.00 | 16.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.63 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 3 | 30 | OK | 47.22 | 955.56 | 93.33 | 0.00 | 6.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.63 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 3 | 30 | OK | 328.28 | 943.26 | 96.67 | 0.00 | 3.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.83 | 3 | 100.00 | SÍ |
| E4-transitorios-30 | retry | 3 | 30 | OK | 47.85 | 947.18 | 93.33 | 0.00 | 6.67 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.83 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 3 | 30 | OK | 44.28 | 56.92 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 3 | 30 | OK | 29.20 | 51.12 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | baseline | 3 | 30 | OK | 29.15 | 54.53 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 31.36 | 58.14 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 28.01 | 46.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | cb | 3 | 30 | OK | 33.45 | 56.02 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 29.46 | 546.53 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 33.27 | 540.18 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | full | 3 | 30 | OK | 29.09 | 554.54 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 3 | 30 | OK | 945.87 | 959.92 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 3 | 30 | OK | 938.01 | 959.42 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E5-caida-sostenida | retry | 3 | 30 | OK | 937.14 | 959.51 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 6.00 | 3 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 102.17 | 102.17 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 28.32 | 28.32 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 27.94 | 27.94 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 24.59 | 24.59 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | baseline | 5 | 1 | sondeos hasta completa | 25.39 | 25.39 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 102 | sondeos hasta completa | 24.34 | 44.95 | 0.98 | 0.00 | 99.02 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 23.72 | 42.21 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 22.36 | 39.57 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 102 | sondeos hasta completa | 24.75 | 44.77 | 0.98 | 0.00 | 99.02 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | cb | 5 | 103 | sondeos hasta completa | 23.44 | 40.13 | 0.97 | 0.00 | 99.03 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 97 | sondeos hasta completa | 30.45 | 46.28 | 1.03 | 0.00 | 98.97 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 99 | sondeos hasta completa | 23.53 | 41.34 | 1.01 | 0.00 | 98.99 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 100 | sondeos hasta completa | 24.79 | 40.96 | 1.00 | 0.00 | 99.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 97 | sondeos hasta completa | 24.13 | 47.38 | 1.03 | 0.00 | 98.97 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | full | 5 | 98 | sondeos hasta completa | 23.88 | 45.02 | 1.02 | 0.00 | 98.98 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.02 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 43.29 | 43.29 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 30.27 | 30.27 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 48.35 | 48.35 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 36.36 | 36.36 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E6-recuperacion | retry | 5 | 1 | sondeos hasta completa | 54.19 | 54.19 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 3 | 30 | OK | 29.07 | 49.99 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 3 | 30 | OK | 28.10 | 48.05 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | baseline | 3 | 30 | OK | 30.20 | 42.07 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 3 | 30 | OK | 30.37 | 46.02 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 3 | 30 | OK | 25.45 | 38.63 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E7-datos-desactualizados | full | 3 | 30 | OK | 26.38 | 59.34 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 100.00 | 2 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 36.98 | 54.66 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 28.95 | 51.39 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | baseline | 3 | 30 | OK | 27.09 | 44.26 | 0.00 | 0.00 | 100.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 2.00 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 26.78 | 57.34 | 0.00 | 0.00 | 16.67 | 0.00 | 83.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 25.91 | 51.89 | 0.00 | 0.00 | 16.67 | 0.00 | 83.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |
| E8-respuesta-incompleta | full | 3 | 30 | OK | 25.77 | 79.97 | 0.00 | 0.00 | 16.67 | 0.00 | 83.33 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0 | 0.33 | 1 | 100.00 | SÍ |

## Recuperación (E6)

`t0` = instante en que el simulador vuelve a `down=false`. La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).

| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 1 | 1 | 10 | 2.0 | 0 | 0 | 0.109 | 1 | SÍ |
| baseline | 2 | 1 | 10 | 2.0 | 0 | 0 | 0.031 | 1 | SÍ |
| baseline | 3 | 1 | 10 | 2.0 | 0 | 0 | 0.030 | 1 | SÍ |
| baseline | 4 | 1 | 10 | 2.0 | 0 | 0 | 0.027 | 1 | SÍ |
| baseline | 5 | 1 | 10 | 1.9 | 0 | 0 | 0.028 | 1 | SÍ |
| cb | 1 | 102 | 10 | 1.9 | 0 | 0 | 28.987 | 102 | SÍ |
| cb | 2 | 103 | 10 | 1.9 | 0 | 0 | 29.174 | 103 | SÍ |
| cb | 3 | 103 | 10 | 1.9 | 0 | 0 | 29.114 | 103 | SÍ |
| cb | 4 | 102 | 10 | 1.9 | 0 | 0 | 29.008 | 102 | SÍ |
| cb | 5 | 103 | 10 | 1.9 | 0 | 0 | 29.051 | 103 | SÍ |
| full | 1 | 97 | 10 | 3.8 | 0 | 0 | 27.846 | 97 | SÍ |
| full | 2 | 99 | 10 | 3.7 | 0 | 0 | 27.929 | 99 | SÍ |
| full | 3 | 100 | 10 | 3.7 | 0 | 0 | 27.863 | 100 | SÍ |
| full | 4 | 97 | 10 | 3.7 | 0 | 0 | 27.774 | 97 | SÍ |
| full | 5 | 98 | 10 | 3.8 | 0 | 0 | 27.782 | 98 | SÍ |
| retry | 1 | 1 | 10 | 11.1 | 0 | 0 | 0.046 | 1 | SÍ |
| retry | 2 | 1 | 10 | 11.1 | 0 | 0 | 0.033 | 1 | SÍ |
| retry | 3 | 1 | 10 | 11.0 | 0 | 0 | 0.076 | 1 | SÍ |
| retry | 4 | 1 | 10 | 11.1 | 0 | 0 | 0.039 | 1 | SÍ |
| retry | 5 | 1 | 10 | 11.1 | 0 | 0 | 0.075 | 1 | SÍ |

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
| E3-lento-2500 | cb | 1 | OPEN | 2026-12-21T01:40:36.860883468Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 2 | OPEN | 2026-12-21T02:07:37.869249261Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | cb | 3 | OPEN | 2026-12-21T02:38:26.530000281Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 1 | OPEN | 2026-12-21T01:46:36.189444691Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 2 | OPEN | 2026-12-21T02:13:12.161407947Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | full | 3 | OPEN | 2026-12-21T02:45:39.321503685Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E3-lento-2500 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | retry | 2 | CLOSED |  | cb=200,events=200 |
| E3-lento-2500 | retry | 3 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | cb | 3 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 1 | OPEN | 2026-12-21T01:47:05.399514190Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | full | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | full | 3 | OPEN | 2026-12-21T02:47:13.127543447Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E4-transitorios-30 | retry | 1 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 2 | CLOSED |  | cb=200,events=200 |
| E4-transitorios-30 | retry | 3 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | cb | 1 | OPEN | 2026-12-21T01:41:26.731035221Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 2 | OPEN | 2026-12-21T02:08:27.476780007Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | cb | 3 | OPEN | 2026-12-21T02:39:15.842747334Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 1 | OPEN | 2026-12-21T01:47:31.594449871Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 2 | OPEN | 2026-12-21T02:15:02.503187155Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | full | 3 | OPEN | 2026-12-21T02:47:34.678248212Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E5-caida-sostenida | retry | 1 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | retry | 2 | CLOSED |  | cb=200,events=200 |
| E5-caida-sostenida | retry | 3 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 1 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 2 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 3 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 4 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | baseline | 5 | CLOSED |  | cb=200,events=200 |
| E6-recuperacion | cb | 1 | HALF_OPEN | 2026-12-21T01:42:21.408778181Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 2 | HALF_OPEN | 2026-12-21T02:10:10.334185238Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 3 | HALF_OPEN | 2026-12-21T02:40:58.903157533Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 4 | HALF_OPEN | 2026-12-21T02:54:26.789140170Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | cb | 5 | HALF_OPEN | 2026-12-21T03:03:27.598662023Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 1 | HALF_OPEN | 2026-12-21T01:48:28.075067328Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 2 | HALF_OPEN | 2026-12-21T02:15:58.946124434Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 3 | HALF_OPEN | 2026-12-21T02:48:31.134073332Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 4 | HALF_OPEN | 2026-12-21T02:56:17.687588311Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
| E6-recuperacion | full | 5 | HALF_OPEN | 2026-12-21T03:05:18.511874966Z[Etc/UTC]:OPEN→HALF_OPEN | cb=200,events=200 |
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
| E8-respuesta-incompleta | full | 1 | OPEN | 2026-12-21T01:50:01.567710004Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 2 | OPEN | 2026-12-21T02:17:56.333710054Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
| E8-respuesta-incompleta | full | 3 | OPEN | 2026-12-21T02:49:15.811404732Z[Etc/UTC]:CLOSED→OPEN | cb=200,events=200 |
