# OE6 · Corrección y repetición de E8

**[NOTE]** El 21 de diciembre de 2026 se validó el commit `fb321802dda14550fb0d5752bc4c3d200d651a28` en el laboratorio local con Sim-A y Sim-C sanos y fallos sobre Sim-B. La [serie previa](../2026-12-21-0051-cc522ca/run-record.md) se conserva intacta. El piloto y la serie definitiva de esta carpeta repiten las combinaciones afectadas. Los resultados de ambos commits se mantienen separados.

## 1. Causa y corrección

**[BUG]** Integración ya distinguía el rechazo por circuito abierto mediante HTTP 503 con tipo `urn:interwallets:integration:circuit_open`. Consultas descartaba esa distinción y el evaluador exigía una respuesta incompleta incluso cuando no hubo llamada al proveedor.

**[SPEC]** La API de saldos conserva el estado `unavailable` y los importes desconocidos en null. El motivo opcional de la billetera refleja la causa final de las lecturas fallidas cuando coinciden. La web distingue la pausa temporal de la información incompleta y de la indisponibilidad genérica. Si las causas difieren se omite el motivo. Un 503 genérico no basta para declarar circuito abierto.

En E8 el evaluador exige dos lecturas de B para `incomplete_response`. Solo acepta `circuit_open` en la ejecución con full, cero lecturas y estado OPEN verificado. Un motivo ausente sigue siendo incorrecto. En el resto de escenarios con reintentos el rechazo puede llegar después de un intento efectivo. Hubo 12 consultas definitivas con ese patrón fuera de E8, tres en E3, una en E4, tres en E5 y cinco en E6. El motivo describe el desenlace de la lectura, sin afirmar que no existieron intentos anteriores.

## 2. Resultados

**[NOTE]** Se conservaron los [umbrales originales](thresholds.json) sin recalibración. El SHA de esa ficha corresponde a la calibración previa. Cada CSV identifica el commit medido. Se repitieron E8 con baseline y full y E3 a E6 con cb y full.

| Fase | Celdas | Consultas medidas | Completas | Parciales correctas | Incorrectas | Fallidas |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Piloto | 10 | 294 | 10 | 284 | 0 | 0 |
| Definitiva ordinaria | 24 | 720 | 105 | 615 | 0 | 0 |
| E6 caída | 10 | 100 | 0 | 100 | 0 | 0 |
| E6 recuperación, mismas 10 celdas | — | 999 | 10 | 989 | 0 | 0 |
| Definitiva total | 34 | 1819 | 115 | 1704 | 0 | 0 |

En el piloto, E8 full pasó de cinco incorrectas a cero. En la definitiva E8 baseline produjo 90 parciales con respuesta incompleta. En full, cada ronda registró cinco respuestas incompletas y 25 pausas, con 50 rechazos de lecturas por ronda en el contador independiente del circuito. Las 75 observaciones que incumplían en la serie previa tienen ahora su equivalente correctamente identificado. Se verificaron las 180 respuestas de E8 sin saldos ficticios. La alarma STOP fue falsa en ambas fases.

El mayor P95 ordinario definitivo fue 2994,25 ms en E3 full r2, dentro de L de 3576 ms. El piloto alcanzó 3518,26 ms. Los diez ensayos de recuperación definitiva quedaron dentro de R de 33,576 s.

| Perfil | Recuperaciones en segundos | Mediana | P95 |
| --- | --- | ---: | ---: |
| cb | 28,860 · 29,123 · 29,036 · 29,104 · 28,970 | 29,036 | 29,1192 |
| full | 27,791 · 27,972 · 27,874 · 27,778 · 27,893 | 27,874 | 27,9562 |

## 3. Controles y alcance

**[NOTE]** Se comprobaron 2333 identificadores únicos, incluidos 220 calentamientos excluidos de las métricas. A y C mantuvieron los importes esperados. No hubo 401, 429, renovación de token, cambios de imagen entre inicio y cierre ni reinicios automáticos registrados en las capturas. La evidencia mide consultas secuenciales y no acredita carga concurrente ni producción.

Pasaron 58 pruebas de Consultas, 53 de Integración, 173 de la web y 7 del evaluador, el control de tipos, ESLint de los archivos web modificados y la verificación sin conexión de los datos históricos de etapa 4. La prueba web usa renderizado de componentes. No se ejecutó un recorrido manual en producción.

- [Método y filtros](method.md)
- [Piloto](piloto/observations.csv) y [alarmas del piloto](piloto/alarms.json)
- [Mediciones definitivas](final/observations.csv), [proporciones](final/rates.csv) y [alarmas](final/alarms.json)
- [Comparación de E8](final/differences.csv), [respuestas](final/contrast/), [circuitos](final/cb/) y [datos originales](final/raw/final/)
