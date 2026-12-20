# Diagnóstico de la latencia ~2,1 s en E1

## Pregunta

El piloto inicial mostró mediana de ~2,1 s en E1 en todos los perfiles, incluso con el circuit breaker abierto. El valor esperado era de decenas a pocos cientos de ms.

## Medición con `curl -w`

Con token vigente, contra `http://localhost:8080/api/queries/balances` y `http://127.0.0.1:8080/api/queries/balances`:

```text
=== localhost ===
dns=0.000056 connect=0.001195 ttfb=0.095699 total=0.095767 code=200
dns=0.000057 connect=0.001312 ttfb=0.052918 total=0.053017 code=200
dns=0.000057 connect=0.001050 ttfb=0.045854 total=0.045932 code=200
dns=0.000058 connect=0.001232 ttfb=0.048698 total=0.048847 code=200
dns=0.000059 connect=0.001070 ttfb=0.053996 total=0.054108 code=200
=== 127.0.0.1 ===
dns=0.000067 connect=0.000876 ttfb=0.047532 total=0.047532 code=200
dns=0.000060 connect=0.000799 ttfb=0.044734 total=0.044825 code=200
dns=0.000053 connect=0.000767 ttfb=0.052871 total=0.053149 code=200
dns=0.000062 connect=0.000783 ttfb=0.063984 total=0.064461 code=200
dns=0.000093 connect=0.001187 ttfb=0.051882 total=0.052028 code=200
```

`dns` y `connect` son despreciables en ambos casos; el tiempo está en `ttfb` (procesamiento de la petición), no en la resolución DNS de `curl`.

## Medición con el cliente del harness (`urllib`)

| Destino | Status | Mediana | Muestras (ms) |
|---|---|---:|---|
| `http://localhost:8080/api/queries/balances` | 200 | 2 097,7 ms | 2 148,1 / 2 146,5 / 2 136,3 / 2 106,5 / 2 109,6 |
| `http://127.0.0.1:8080/api/queries/balances` | 200 | 53,9 ms | 53,9 / 60,5 / 51,0 / 71,1 / 51,9 |
| `http://127.0.0.1:8085/api/queries/balances` (query-service directo) | 200 | 50,7 ms | 80,7 / 68,4 / 54,9 / 43,2 / 48,5 |
| `http://127.0.0.1:9002/v1/wallets/B10001/balance` (sim-b directo) | 200 | 5,3 ms | 4,9 / 5,8 / 26,4 / 5,1 / 5,3 |

## Causa

`localhost` resuelve primero a IPv6:

```text
getaddrinfo localhost 0.72 ms [('AF_INET6', ('::1', 8080, 0, 0)), ('AF_INET', ('127.0.0.1', 8080))]
getaddrinfo 127.0.0.1 0.03 ms [('AF_INET', ('127.0.0.1', 8080))]
::1:8080      connect_err_ms=2048.1 [WinError 10061] conexión rechazada
127.0.0.1:8080 connect_ok_ms=15.6
```

Los contenedores publican el gateway solo en IPv4 (`127.0.0.1:8080`). El cliente Python probaba `::1`, esperaba ~2 s a que fallara y recién entonces usaba `127.0.0.1`. No hay salto lento dentro del stack: query-service responde en decenas de ms y sim-b en unos ms.

## Corrección aplicada

- `scripts/resilience/run_resilience.py`: valores por defecto `--gateway-url`, `--keycloak-url`, `--sim-a-admin` y `--sim-b-admin` usan `127.0.0.1`.
- `scripts/resilience/run_matrix.py`: valores por defecto y las esperas `wait_healthy` usan `127.0.0.1`.
- Consulta manual de fase 2: se mantuvo `http://localhost:8080/...` con `curl`, que devolvió HTTP 200 y coincidió con la semilla (`manual-balance-response.json`).

## Conclusión

La sobrecarga de ~2,1 s era un artefacto del cliente Python por IPv6, no una degradación de resiliencia del gateway, query-service, integration-service, Eureka, JWKS, Redis ni de los simuladores. Tras el cambio, E1 queda en el rango esperado (decenas a pocos cientos de ms).
