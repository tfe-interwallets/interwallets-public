# OE6 · Cierre del piloto de resiliencia (3A)
**Version 1.0.0** · InterWallets · 2026-12-20 · Serie 2026-12-20-0111-4dd0e84a

---

## AI READING INSTRUCTION

Leé [SPEC] para reproducir la calibración y [BUG] para interpretar la incidencia. [NOTE] resume las observaciones. [?] identifica lo pendiente.

---

## 1. Decisión y límites definitivos

**[SPEC]**
A las 01:44 UTC del 20 de diciembre de 2026, Codex cerró el piloto local de la PR #59 con 28/28 celdas válidas. Decisión técnica según el [protocolo 1.0.0](../../../plans/oe6-resilience-protocol.md) y la [guía de ejecución](../../../../scripts/resilience/README.md) — iniciar la serie final en una carpeta nueva cuando se autorice la etapa 3B. Conservar esta ficha y ratificar la misma configuración. Un cambio de tiempos, reintentos, antigüedad o recursos requiere recalibración previa.

| Perfil | E1 completas correctas / previstas | P95 E1 (ms) | R definitivo (s) | E6 observado (s) | Sondeos |
| --- | ---: | ---: | ---: | ---: | ---: |
| [baseline](piloto/raw/piloto/E1-normal__baseline__r1.csv) | 10/10 | 71,8935 | 3,573 | 0,075 | 1 |
| [retry](piloto/raw/piloto/E1-normal__retry__r1.csv) | 10/10 | 68,9385 | 3,573 | 0,048 | 1 |
| [cb](piloto/raw/piloto/E1-normal__cb__r1.csv) | 10/10 | 46,4715 | 33,573 | 28,974 | 100 |
| [full](piloto/raw/piloto/E1-normal__full__r1.csv) | 10/10 | 72,1285 | 33,573 | 27,868 | 98 |

- **H = 73 ms**. Se interpola el percentil 95 en la posición (n − 1) × 0,95 con índice desde cero y se redondea hacia arriba solo el máximo de los cuatro P95.
- **L = min(5.000, 3.500 + 73) = 3.573 ms**. Cada repetición ordinaria debe tener P95 ≤ L.
- **R = L / 1.000** para baseline y retry. Para cb y full se suman los 30 s de apertura. En E6 cada ensayo debe alcanzar la primera respuesta completa, correcta y vigente en un tiempo ≤ R. La ventana de observación sigue siendo 90 s.
- Se mantienen los criterios del apartado 6 del protocolo, incluido el 100 % de continuidad de A y cero respuestas incorrectas. Estos límites solo se aplican a la serie experimental local.

## 2. Condiciones y trazabilidad

**[SPEC]**
- Rama `feature/oe6-resilience-evaluation`, árbol limpio en `4dd0e84a8b9c439c21dede5d3d67a1839351be49`. [Inicio e imágenes](images.txt) y [semilla sintética](preflight.json). Docker Desktop local sobre Windows NT 10.0.26300, motor Linux x86_64 29.4.3, Compose v5.1.3, 12 CPU y 8.280.821.760 bytes de RAM disponibles para Docker. OpenJDK 25.0.5.1 y Python 3.12.14.
- Proyecto Compose aislado `iw-oe6-pilot-4dd0e84a`, gateway local en 127.0.0.1:8080, límite 50/s y ráfaga 100. Usuario sintético `wallet.user`, cliente `interwallets-eval`, roles wallet-user y viewer, permiso accounts:read y consentimientos de lectura para ambos simuladores. Sin transferencias.
- Conexión 1 s, lectura 2 s, consulta 3,5 s, gateway 5 s, cliente 10 s, vigencia 24 h. Una consulta a la vez, pausa ordinaria 150 ms y de recuperación 250 ms. Cinco calentamientos por celda. Hasta un intento por lectura en baseline y cb, tres en retry y full con esperas de 300 y 600 ms. Circuito de referencia con ventana/mínimo/porcentaje 1.000/1.000/100 y activo con 20/10/50, apertura 30 s y tres llamadas de prueba.
- Los inventarios `images-*.txt` de [piloto](piloto/) y [repetición](recheck/) registran perfil, contenedor, identificadores de imagen y SHA-256 del JAR. Las reconstrucciones cambiaron identificadores de imagen, pero los siete JAR conservaron sus hashes por servicio. Las 29 capturas de [recursos](piloto/resources.txt) y [repetición](recheck/resources.txt) muestran entre 42,47 % y 43,64 % de memoria agregada, sin reinicios inesperados ni cierres por falta de memoria. Son muestras posteriores a cada celda y pueden omitir picos.
- [Método de captura y verificación](validation.md). Cruzar por nombre de celda y orden de consulta los [CSV](piloto/raw/piloto/), el [contraste de respuestas y controles](piloto/contrast/) y los [estados y eventos del circuito](piloto/cb/).

## 3. Alarma y tratamiento de la incidencia

**[BUG]**
La [primera pasada](piloto/matrix.log) del 20 de diciembre, 01:16:03–01:39:51 UTC, produjo [STOP=true](incidents/alarms-initial.json) al revisar la matriz. En la celda 15, E1 con cb, los cinco calentamientos y las diez consultas devolvieron HTTP 503 sin inyección. No se estableció la condición sana de partida. Los contadores de B no acreditan lecturas de esas consultas y ambos circuitos permanecieron cerrados. El [gateway](incidents/cb-e1/discovery.txt) informó que no encontraba query-service hasta las 01:28:57 UTC, antes de la sonda satisfactoria y del inicio de la celda a las 01:29:01. Es compatible con inestabilidad de descubrimiento tras el cambio de perfil. Falta evidencia para atribuir cada 503 a esa causa.

Se invalidó la celda completa por calentamiento fallido. Se preservaron [los datos originales](incidents/cb-e1/) para evaluar el riesgo de arranque. Al incluir ese intento, hubo diez fallos entre 490 consultas medidas. La continuidad de la muestra calibrada se refiere al entorno estabilizado.

**[NOTE]**
La [repetición aislada](recheck/matrix.log) agregó 60 s antes de la sonda de disponibilidad, fuera del calentamiento y la medición. Mismos binarios, parámetros y escenario. Entre 01:42:02 y 01:42:07 UTC se obtuvieron 5/5 calentamientos y 10/10 consultas completas. En `piloto` se conservan las primeras 27 celdas válidas y una copia de esta repetición. Los registros de secuencia y recursos de cada pasada siguen separados. Contar la repetición una sola vez. Para 3B, esperar estabilización tras cada cambio de perfil y verificar el calentamiento antes de medir. Conservar cualquier fallo del sistema ya estabilizado como incumplimiento.

## 4. Revisión de resultados

**[NOTE]**
El [control final](piloto/alarms.json) dio `STOP=false`. Sin 401, 429, renovaciones de token, errores de clasificación ni aperturas en baseline. Se verificaron 140 calentamientos y 480 consultas con HTTP 200, identificadores de correlación distintos y las dos cuentas de A correctas. Se excluyeron los calentamientos de los cálculos.

| Fase | Consultas | Completas | Parciales |
| --- | ---: | ---: | ---: |
| Ordinarias | 240 | 115 | 125 |
| E6 durante la caída | 40 | 0 | 40 |
| E6 sondeos de recuperación | 200 | 4 | 196 |
| Total | 480 | 119 | 361 |

Consultar el [resumen generado](piloto/summary.md) y el [contraste por celda](piloto/cross-check.csv). En E6, `n`, proporciones, latencias y medias de llamadas del contraste se refieren a sondeos. `outage` cuenta la caída y `max_endpoint` y `zero_calls` incluyen ambas fases.

- **E1–E3**. E1 y E2 dieron 40/40 completas cada uno. Con 2.500 ms de demora en E3, las 40 respuestas preservaron A y fueron parciales. El P95 ordinario más alto fue 3.545,1485 ms en E3 con retry, apenas 27,8515 ms por debajo de L. Mantener el límite aunque una futura repetición lo exceda.
- **E4**. En orden baseline, retry, cb y full hubo 7, 9, 9 y 10 completas de diez. El P95 fue 82,419, 988,0405, 83,468 y 984,1955 ms y las llamadas medias a B fueron 2, 3,2, 2 y 3,3. Los reintentos tuvieron coste. La inyección aleatoria y la muestra reducida impiden atribuir superioridad a un perfil.
- **E5**. Las 40 respuestas fueron parciales. Las llamadas medias a B fueron 2, 6, 1 y 1. El circuito de B pasó a OPEN en cb y full, que evitaron toda llamada en 5/10 y 8/10 consultas respectivamente. Se respetaron los máximos por lectura.
- **E6**. Se observaron cuatro recuperaciones dentro de R, una por perfil. Con n = 1 por perfil, mediana, P95 y extremos coinciden con su único tiempo. En cb y full se reanudaron lecturas en HALF_OPEN. La primera respuesta completa no demuestra el cierre posterior del circuito.
- **E7 y E8**. Solo baseline y full. En E7 las 20 respuestas parciales excluyeron los dos saldos antiguos de B de los totales y conservaron 125.075 centavos ARS y 48.000 centavos USD disponibles de A. En E8 las 20 parciales mantuvieron la información faltante sin inventar saldos cero.

## 5. Fase final y dictamen

**[?]**
Quedan pendientes las 72 celdas ordinarias y los 20 ensayos de recuperación de la serie final, las comparaciones por repetición y el dictamen por requisito del apartado 4.3.3 según la [ficha](../../../plans/oe6-run-record.md). Separar los resultados de 3B de esta calibración. El piloto secuencial no evalúa carga concurrente ni acredita prestaciones en producción.
