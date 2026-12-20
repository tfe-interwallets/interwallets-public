# [NOTE] Alarma STOP del piloto: `baseline` abre el circuit breaker

## [SPEC] Hecho observado

El piloto terminó con `MATRIX DONE` (28/28 celdas) y `check_alarms.py` devolvió
`"STOP": true` exclusivamente por `cb_baseline_open`:

- `E3-lento-2500/baseline/r1:state=OPEN,opened=False`
- `E5-caida-sostenida/baseline/r1:state=OPEN,opened=False`
- `E6-recuperacion/baseline/r1:state=OPEN,opened=False`
- `E8-respuesta-incompleta/baseline/r1:state=OPEN,opened=False`

Los eventos crudos confirman una transición real `CLOSED→OPEN` por celda, p. ej.:

- `E3-lento-2500__baseline__r1.cb.json`: `2026-12-18T12:37:46.241939982Z[Etc/UTC]:CLOSED→OPEN`
- `E5-caida-sostenida__baseline__r1.cb.json`: `2026-12-18T12:39:56.852456886Z[Etc/UTC]:CLOSED→OPEN`
- `E6-recuperacion__baseline__r1.cb.json`: `2026-12-18T12:40:57.268947915Z[Etc/UTC]:CLOSED→OPEN`
- `E8-respuesta-incompleta__baseline__r1.cb.json`: `2026-12-18T12:43:26.660667293Z[Etc/UTC]:CLOSED→OPEN`

El resto de alarmas quedó en cero: `e1_non_completa=0`, `http_401=0`, `http_429=0`,
`incorrecta=0`, `cells_wrong_n=[]` y
`baseline_cells_over_1_attempt_per_endpoint=[]`.

## [NOTE] Causa

`application.yml` declara, para `resilience4j.circuitbreaker.configs.provider-default`:

- `sliding-window-size: 20`
- `minimum-number-of-calls: 1000`
- `failure-rate-threshold: 100`

El plan `docs/plans/oe6-resilience-evaluation.md` asumía que `1000` impedía abrir
el CB durante la corrida. Esa suposición es incorrecta: Resilience4j 2.4.0, en
`CircuitBreakerMetrics` (fuente `resilience4j-circuitbreaker-2.4.0-sources.jar`),
calcula para ventanas **count-based**:

```java
this.minimumNumberOfCalls = Math
    .min(circuitBreakerConfig.getMinimumNumberOfCalls(), slidingWindowSize);
```

Es decir, `min(1000, 20) = 20`. Con 20 fallos y `failureRate=100%`, se cumple
`failureRate >= failureRateThreshold` y `ClosedState.checkIfThresholdsExceeded`
transiciona a `OPEN`. El snapshot de E3 `baseline` muestra `bufferedCalls=20`,
`failedCalls=20`, `failureRate="100.0%"`, `failureRateThreshold="100.0%"` y
`notPermittedCalls=10`.

No es un artefacto del harness ni de la sonda de readiness: los CSV muestran
errores reales del proveedor B y el evento de transición está capturado del
Actuator con token.

## [NOTE] Consecuencia sobre E6

En las cuatro celdas de `E6-recuperacion` las 10 observaciones de la fase
`recovery` llegan con `missing=['sim-b']`, `unavailable_marked=True` y
`attempts_b_balance_delta=0`: el CB abierto rechaza las llamadas sin llegar al
simulador, aunque el control `down=false` ya se aplicó. Por eso la recuperación
se mide como `parcial` en todos los perfiles y no aporta evidencia del tiempo de
recuperación real.

## [NOTE] Alcance temporal de la alarma

Se detuvo el piloto inicial antes de iniciar la fase final. Posteriormente se corrigió la ventana en `baseline` y `retry` (`48ad600`). La [verificación rápida](summary-verificacion.md) registró recuperación en los cuatro perfiles. La [ejecución final](summary.md) se interrumpió tras nueve celdas. Consultar la [procedencia de las series](environment.md) antes de comparar mediciones.
