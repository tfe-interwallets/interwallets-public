# OE6 · Evaluación final de resiliencia (3B)
**Version 1.0.0** · InterWallets · 20 de diciembre de 2026 · Serie 2026-12-20-1807-8972d8f

---

## AI READING INSTRUCTION

Leé [SPEC] para identificar el alcance y los criterios. [NOTE] resume los resultados medidos. [?] señala evidencia pendiente.

---

## 1. Conclusión para el apartado 4.3.3

**[NOTE]**
En esta serie local, los cuatro perfiles conservaron las dos cuentas correctas de Sim-A en todas las consultas. La elección depende del fallo de Sim-B. Con fallos transitorios, `retry` obtuvo más respuestas completas a costa de más llamadas y mayor latencia. En caídas sostenidas, `cb` y `full` redujeron el tráfico hacia B, pero tardaron más en volver a mostrar sus saldos una vez restablecido el servicio. Ningún perfil fue el mejor en todas las condiciones.

| Fase | Celdas | Consultas | Completas correctas | Parciales correctas | Fallidas | Incorrectas |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| E1–E5, E7 y E8 | 72 | 2.160 | 951 | 1.209 | 0 | 0 |
| E6 con B caído | 20 | 200 | 0 | 200 | 0 | 0 |
| E6 tras restablecer B | Las mismas 20 | 1.024 | 20 | 1.004 | 0 | 0 |
| Total | 92 | 3.384 | 971 | 2.413 | 0 | 0 |

Quedan fuera los sondeos de disponibilidad y los 460 calentamientos. La proporción global depende de la frecuencia de sondeo y del tiempo de apertura del circuito. Para comparar perfiles se usa cada escenario por separado.

## 2. Identificación y validez

**[SPEC]**
- Ejecución local de Codex en `feature/oe6-resilience-evaluation`, SHA `8972d8f844f895de95dfd18948cbffbf8da53efa`, árbol limpio antes de crear la carpeta de resultados. [Secuencia UTC](final/matrix.log) desde las 18:09:18 hasta las 19:55:35. Se respetó el orden de repetición, perfil y escenario del [protocolo 1.0.0](../../../plans/oe6-resilience-protocol.md).
- La [calibración de 3A](../2026-12-20-0111-4dd0e84a/run-record.md) se cerró antes de medir. Se mantuvieron H = 73 ms, L = 3.573 ms por P95 ordinario y R = 3,573 s para baseline y retry, 33,573 s para cb y full. Sin reajustes ni mezcla de observaciones del piloto.
- El cambio de SHA desde `4dd0e84` solo agregó documentación y evidencias. Los [inventarios](images.txt) inicial y de cada cambio de perfil conservaron los siete SHA-256 de los JAR del piloto. Se comprobó el perfil activo de integración. La evaluación se limita a esa versión con Sim-A y Sim-B. La rama principal incorpora cambios adicionales de Sim-C.
- Mismo equipo Windows, Docker Desktop Linux x86_64, motor 29.4.3, Compose v5.1.3, 12 CPU, 7,712 GiB y Python 3.12.14. Docker informó 8.280.817.664 bytes, 4.096 menos tras el arranque, con la misma asignación de recursos. Red local, proyecto aislado `iw-oe6-final-8972d8f`, gateway 127.0.0.1:8080, tasa 50/s y ráfaga 100.
- Cliente sintético `interwallets-eval`, usuario `wallet.user`, roles wallet-user y wallet-viewer, permiso accounts:read y consentimientos READ. Durante el alta y las sondas iniciales hubo HTTP 503 y 500 antes de estabilizarse el entorno. Se verificaron las [cuatro cuentas y los totales](preflight.json) antes de medir. Se esperaron 60 s tras comprobar la disponibilidad en cada cambio de perfil, antes de la sonda funcional. Entre celdas del mismo perfil se reiniciaron integración y gateway.
- Misma configuración del piloto. Lectura 2 s, conexión 1 s, consulta 3,5 s, gateway 5 s, cliente 10 s y antigüedad máxima 24 h. Pausas de 150 ms entre consultas ordinarias y 250 ms entre sondeos. Reintentos con esperas de 300 y 600 ms. Circuito activo con ventana 20, mínimo 10, umbral 50 %, apertura 30 s y tres pruebas en semiabierto. Referencia con ventana 1.000, mínimo 1.000 y umbral 100 %.
- Las [92 capturas](final/resources.txt) registraron entre 44,84 % y 51,95 % de memoria agregada, sin reinicios inesperados ni cierres por falta de memoria. Son muestras al terminar cada celda y pueden omitir picos. Se conserva el [registro de Docker](final/docker-stats-final.txt).

**[NOTE]**
Se verificaron 92 claves distintas, tamaños, SHA, orden de observación, inyecciones, calentamientos, saldos, antigüedad, totales, contadores y eventos del circuito. Los 3.384 identificadores de correlación de las consultas medidas fueron distintos. Las [alarmas](final/alarms.json) dieron `STOP=false`, sin 401, 429 ni renovaciones de token. No se descartaron ni reemplazaron celdas.

## 3. Comparación por escenario

**[NOTE]**
Cada perfil aplicable aporta tres repeticiones de 30 consultas por escenario ordinario. Los P95 de las tablas son las medianas de los tres P95, calculados por interpolación lineal. Para decidir cumplimiento se examinó cada repetición sin redondear. Las llamadas se cuentan por endpoint de saldo de B. Cada consulta sana lee dos cuentas.

### E1, E2 y E3 · Demora y límites

E1 y E2 dieron 360/360 completas cada uno, incluso con 1.500 ms de demora en E2. En E1 hubo exactamente dos lecturas de B por consulta. Con 2.500 ms en E3 las 360 respuestas fueron parciales correctas. El P95 más alto de las 72 celdas fue 3.539,22 ms en E3 con retry, unos 34 ms por debajo de L. Con retry, E3 generó 5,93 llamadas de media frente a 2 en baseline sin recuperar más saldos.

### E4 · Fallos transitorios de probabilidad 0,30

| Perfil | Completas por repetición | Total de 90 | Porcentaje | P95 (ms) | Llamadas medias |
| --- | --- | ---: | ---: | ---: | ---: |
| baseline | 12, 15, 11 | 38 | 42,22 % | 61,26 | 2,00 |
| retry | 28, 29, 28 | 85 | 94,44 % | 949,58 | 2,90 |
| cb | 16, 14, 5 | 35 | 38,89 % | 46,99 | 1,67 |
| full | 14, 29, 30 | 73 | 81,11 % | 941,74 | 2,52 |

El circuito terminó abierto en la tercera repetición de cb y en la primera de full. En ellas se observaron 15 y 13 consultas sin lecturas a B, respectivamente. Las secuencias de fallos aleatorios pueden diferir entre perfiles. La comparación es descriptiva y el orden fijo puede introducir deriva temporal.

### E5 · Caída sostenida

| Perfil | Parciales correctas | Consultas sin lecturas a B | Llamadas medias | P95 (ms) |
| --- | ---: | ---: | ---: | ---: |
| baseline | 90/90 | 0 | 2,00 | 50,43 |
| retry | 90/90 | 0 | 6,00 | 958,58 |
| cb | 90/90 | 75 | 0,33 | 50,79 |
| full | 90/90 | 84 | 0,33 | 537,72 |

En las tres repeticiones de cb y full se confirmó el paso de CLOSED a OPEN en B. Ambos realizaron 30 lecturas de B en 90 consultas, frente a 180 en baseline y 540 en retry. En full las lecturas se concentraron en menos consultas por los reintentos.

### E6 · Recuperación

Se midió desde la confirmación de `down=false` hasta la primera respuesta completa, correcta y vigente, incluida la lectura posterior de contadores. La ventana fue de 90 s. Se separaron los diez intentos de caída por ensayo y los sondeos reales. Todos los tiempos están en segundos.

| Perfil | r1 | r2 | r3 | r4 | r5 | Mediana | P95 | Rango | Sondeos |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | ---: |
| baseline | 0,047 | 0,039 | 0,046 | 0,031 | 0,049 | 0,046 | 0,0486 | 0,031–0,049 | 5 |
| retry | 0,044 | 0,034 | 0,027 | 0,030 | 0,034 | 0,034 | 0,0420 | 0,027–0,044 | 5 |
| cb | 29,095 | 29,107 | 29,124 | 29,000 | 29,073 | 29,095 | 29,1206 | 29,000–29,124 | 517 |
| full | 27,901 | 27,838 | 27,983 | 27,997 | 28,023 | 27,983 | 28,0178 | 27,838–28,023 | 497 |

Las 20 recuperaciones se observaron a tiempo, sin casos tardíos ni ausentes. En los diez ensayos de cb y full el circuito de B pasó a HALF_OPEN. La primera lectura completa permite verificar la reanudación de la consulta. El cierre posterior del circuito queda sin verificar.

### E7 y E8 · Calidad de los saldos

En baseline y full, E7 produjo 180/180 parciales correctas. Se marcaron los dos datos antiguos de B y se excluyeron de los totales. Se conservaron 125.075 centavos ARS y 48.000 centavos USD disponibles de A. En E8 se verificaron 180/180 parciales sin convertir importes desconocidos en cero. Ambos escenarios quedan fuera de la matriz de retry y cb.

## 4. Dictamen por requisito

**[SPEC]**
El dictamen se limita a las lecturas de saldo ensayadas. Cada fila se aplica individualmente a los perfiles indicados en cada escenario y a todas sus repeticiones. Las [observaciones](observations.csv) identifican escenario, perfil, repetición, fase, tamaños y evidencia.

| Requisito | Escenario y perfil | Dictamen | Criterio y resultado |
| --- | --- | --- | --- |
| RF-18, RNF-13 | E1–E6 todos, E7–E8 baseline y full | Cumple en API | Cero incorrectas. Importes, tipos, vigencia y totales contrastados en 3.384 consultas |
| RNF-14, RNF-15, RNF-19 | Todas las celdas aplicables | Cumple | A correcta en el 100 % de consultas y cero fallidas |
| RF-39, RNF-16 | E2 y E3, todos | Cumple | Demoras verificadas. 360 completas en E2 y 360 parciales en E3 |
| RNF-17 | Todas las celdas aplicables | Cumple en lecturas | Máximo por endpoint de 1 para baseline y cb y de 3 para retry y full. Las escrituras quedan fuera del ensayo |
| RNF-18 | E5 y E6, cb y full | Cumple | Apertura y supresión de llamadas en E5 y reanudación de lecturas en E6 |
| RNF-18 | E5 y E6, baseline y retry | Cumple como control | Permanecieron cerrados. No aplica exigir apertura |
| RF-47, RNF-20 | E1–E5 todos, E7–E8 baseline y full | Cumple en consultas por gateway | P95 ≤ 3.573 ms en 72/72 celdas ordinarias |
| RNF-22 | E6, todos | Cumple | 20 de 20 recuperaciones dentro de R |
| RF-18 | E7 y E8, retry y cb | No aplica | Comparación prevista únicamente para baseline y full |

**[?]**
- RF-17 y RF-18 quedan sin verificar en interfaz. La matriz solo ejercita la API.
- RF-46 y RNF-30 quedan sin verificar de extremo a extremo. La cabecera de respuesta permite identificar cada consulta, pero una búsqueda del primer identificador de E2 con retry, repetición 1, en los registros de gateway, consultas, integración y simuladores no devolvió coincidencias. Los contadores y eventos permiten contrastar la celda, sin reconstruir cada salto.
- RNF-20 queda parcial en su alcance global. Falta aislar el coste del gateway y medir transferencias. RNF-21 queda sin verificar en concurrencia y saturación. RF-42 y el tratamiento de eventos requieren evidencia independiente. La matriz no incluye Kafka, producción, proveedores comerciales ni fallos simultáneos.

## 5. Evidencias y reproducción

**[NOTE]**
- [Observaciones por fase](observations.csv) contiene 112 filas. Los tiempos de inicio y fin delimitan la celda completa. En E6 las dos filas comparten ese intervalo y el estado final del circuito. El CSV original registra el tiempo de cada consulta. Todas las respuestas fueron útiles y por ello coinciden las latencias de respuestas útiles y totales.
- [Diferencias emparejadas](differences.csv) resta baseline del mismo escenario, repetición y fase. Incluye puntos porcentuales de completas, P95 en ms, llamadas medias, segundos de recuperación y medianas de las diferencias. Las columnas vacías de recuperación fuera de esa fase significan que la métrica no aplica.
- Relacionar por nombre de celda los [CSV originales](final/raw/final/), los [controles y respuestas saneadas](final/contrast/) y los [eventos del circuito](final/cb/). El orden en `responses` corresponde al orden del CSV. El [resumen automático](final/summary.md) es auxiliar. La columna `reps` del resumen cuenta repeticiones. Para identificarlas usar `repeticion` en las observaciones.
- El [método de validación](validation.md) permite repetir el análisis sin levantar el entorno.
