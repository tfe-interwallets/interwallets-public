# OE6 · Validación experimental con Sim-C

**[NOTE]** El 21 de diciembre de 2026 (UTC) se ejecutaron las 28 celdas de calibración y las 92 definitivas sobre main `cc522ca26634730505cb94f0058324c8463b7796`. Se completó la medición. **La aceptación estricta de corrección queda pendiente por E8 en full**. No se cambió la aplicación. Esta evidencia corresponde al laboratorio local y a lecturas secuenciales con Sim-C sano.

## 1. Validez

**[SPEC]** Ver [protocolo](../../../plans/oe6-resilience-protocol.md), [adaptación y reproducción](method.md), [calibración](calibration.md) y [límites previos](thresholds.json). El identificador de carpeta corresponde a la preparación. La serie definitiva comenzó a las 01:20:47, después de fijar los límites, y terminó a las 03:05:20 UTC.

**[NOTE]** Los once contenedores mantuvieron las mismas imágenes al inicio y al cierre. En las capturas por celda no hubo reinicios automáticos ni cierres por memoria. Se verificaron 4448 identificadores de correlación únicos entre 474 consultas del piloto, 3374 definitivas y 600 calentamientos excluidos. Se contrastaron controles de fallos, vigencia, importes, moneda, tipo, totales y marcas de completitud. No hubo 401, 429 ni renovaciones del token durante las consultas medidas.

Sim-C aportó 152000 céntimos EUR y 8750000 centavos ARS. El total disponible ARS sumó 8875075 centavos con A. Se ajustó la fecha de las dos cuentas sintéticas de C al día local antes de cada celda. En las últimas cuatro se usó el 21 de diciembre tras esperar fuera de medición hasta las 03:00:02 UTC. No se ensayaron fallos propios de C.

## 2. Serie definitiva

**[NOTE]** Las 92 celdas son válidas como mediciones. Los únicos incumplimientos del evaluador corresponden a tres celdas de E8. Se distinguen 72 celdas ordinarias y 20 ensayos de recuperación con dos fases cada uno.

| Fase | Consultas | Completas | Parciales correctas | Incorrectas | Fallidas |
| --- | ---: | ---: | ---: | ---: | ---: |
| Ordinaria | 2160 | 947 | 1138 | 75 | 0 |
| E6 durante la caída | 200 | 0 | 200 | 0 | 0 |
| E6 tras restablecer B | 1014 | 20 | 994 | 0 | 0 |
| Total | 3374 | 967 | 2332 | 75 | 0 |

- A y C conservaron sus cuentas y saldos en las 3374 consultas. En E7 las 180 respuestas conservaron los dos saldos vencidos de B fuera de los totales.
- Las 72 celdas ordinarias cumplieron L de 3576 ms. El P95 más alto fue 3537,79 ms en E3 retry r1. En E2 las consultas fueron completas y en E3 parciales. En E5 cb y full abrieron el circuito y suprimieron llamadas. Ninguna lectura superó el máximo de intentos del perfil.
- Los 20 ensayos E6 recuperaron datos vigentes a tiempo. Los sondeos tienen peso diferente por perfil. El total agregado no mide la probabilidad de disponibilidad en producción.

| Perfil | E4 completas por ronda de 30 | Lecturas de B en E4 | E6 tiempos en segundos, en orden | Mediana | P95 | Rango |
| --- | --- | ---: | --- | ---: | ---: | --- |
| baseline | 14 / 13 / 12 | 180 | 0,109 · 0,031 · 0,030 · 0,027 · 0,028 | 0,030 | 0,0934 | 0,027–0,109 |
| retry | 28 / 29 / 28 | 249 | 0,046 · 0,033 · 0,076 · 0,039 · 0,075 | 0,046 | 0,0758 | 0,033–0,076 |
| cb | 16 / 15 / 15 | 180 | 28,987 · 29,174 · 29,114 · 29,008 · 29,051 | 29,051 | 29,162 | 28,987–29,174 |
| full | 3 / 29 / 25 | 177 | 27,846 · 27,929 · 27,863 · 27,774 · 27,782 | 27,846 | 27,9158 | 27,774–27,929 |

**[NOTE]** En E4 retry obtuvo 85 completas frente a 39 de baseline con 69 lecturas adicionales. La probabilidad de fallo de 0,30 se aplica por petición. Las secuencias aleatorias no son idénticas. La dispersión de full desaconseja extrapolar el resultado de una sola ronda.

## 3. Revisión de la alarma

**[BUG]** [STOP definitivo](final/alarms.json). En E8 baseline las 90 respuestas fueron parciales correctas. En full, en cada ronda las primeras cinco consultas realizaron dos lecturas de B e informaron `incomplete_response`. Las 25 siguientes no llamaron a B con el circuito abierto. B figuró como no disponible, sin motivo específico, con importes nulos y sin alterar los saldos de A ni C. El evaluador exige ese motivo en toda E8 y calificó 75 de 90 como incorrectas. El piloto mostró el mismo patrón en 5 de 10. Se conservan las clasificaciones originales.

**[?]** Definir el motivo que corresponde al rechazo por circuito abierto y alinear el contrato, el evaluador y sus pruebas antes de declarar conformidad. Una consulta que no llegó a B no demuestra una nueva respuesta malformada. No se atribuyen estas 75 observaciones a un error monetario. La serie tampoco aísla el coste del gateway ni acredita concurrencia, transferencias o comportamiento en producción.

## 4. Evidencias

**[NOTE]** [Resultados por repetición](final/observations.csv), [proporciones y latencia de respuestas útiles](final/rates.csv), [diferencias y medianas frente a baseline](final/differences.csv), [registro de ejecución](final/matrix.log), [contrastes](final/contrast/), [eventos de circuito](final/cb/), [CSV originales](final/raw/final/) y [resultados del piloto](piloto/observations.csv). El resumen automático se conserva como salida secundaria. Las incidencias y la separación de las fases se consultan en observations.csv.
