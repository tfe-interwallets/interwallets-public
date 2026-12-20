# RNF-13: dato antiguo presentado como vigente (hallazgo)

## Condición verificada

`app.query.stale-after=PT24H` (`query-service/application.yml`). Con `staleData=true`, sim-b devuelve `as_of=1735689600000` → `2025-01-01T00:00:00Z`, es decir, muy anterior a 24 h respecto de `2026-12-18`. Evidencia cruda: `e7-sim-b-stale-raw.json`.

Respuesta observada por gateway con `staleData=true` (`e7-sample-response.json`):

```json
{"providerId":"sim-b","status":"ok","accounts":[
  {"maskedRef":"****0001","currency":"USD","balanceType":"LEDGER","cents":987654,
   "updatedAt":"2025-01-01T00:00:00Z","stale":true}, ...]}
```

El campo `stale=true` existe, pero `consultedAt` es la fecha actual y los `totals` siguen con `complete=true`, sin un estado que distinga "dato vigente" de "último dato conocido". El error no es perder el dato (eso sería RNF-11/RNF-13 seguro), sino presentarlo como si estuviera actualizado.

## Reproducción con test que falla (no corregido)

Se agregó `RemoteQueryReaderTests.staleBalanceMustNotBePresentedAsCurrent`:

```java
assertThat(snapshot.providers().getFirst().accounts().get(1).stale()).isTrue();
BalanceTotal staleUsd = snapshot.totals().stream()
        .filter(total -> "USD".equals(total.currency()) && total.balanceType() == BalanceType.AVAILABLE)
        .findFirst().orElseThrow();
assertThat(staleUsd.complete())
        .as("RNF-13: el total con datos de hace 3 días se publica como completo/vigente")
        .isFalse();
```

Comando ejecutado:

```text
.\gradlew.bat :backend:query-service:test --tests "com.interwallets.query.application.RemoteQueryReaderTests" --console=plain
```

Resultado (evidencia de que el test falla, sin arreglo de producción):

```text
RemoteQueryReaderTests > staleBalanceMustNotBePresentedAsCurrent() FAILED
    org.opentest4j.AssertionFailedError at RemoteQueryReaderTests.java:84
14 tests completed, 1 failed
BUILD FAILED
```

## Clasificación del harness

Para no mezclar este hallazgo con "respuesta completa", el harness incorpora la clase `completa_dato_antiguo` y la columna `stale_count`. En el resumen aparece `% completa_dato_antiguo` y `% filas con stale`; E7 deja de contarse como `completa` pura.

## Evolución del hallazgo

**[NOTE]** En la ejecución del 18 de diciembre la prueba `staleBalanceMustNotBePresentedAsCurrent` quedó deshabilitada. La muestra histórica y sus CSV conservan el resultado observado entonces.

**[SPEC]** La corrección de la PR #59 reactiva la prueba. Las cuentas antiguas conservan importe, fecha y `stale=true`. Solo se suman los importes vigentes. Si en una misma moneda y tipo de saldo hay datos vigentes y antiguos, el total es parcial (`complete=false`). Si no queda ningún importe vigente, se omite el total. Una cuenta vigente con saldo cero sí genera un total.

**[?]** Falta repetir E7 con la versión corregida. La prueba automatizada sobre la muestra histórica no equivale a una nueva medición del sistema desplegado.
