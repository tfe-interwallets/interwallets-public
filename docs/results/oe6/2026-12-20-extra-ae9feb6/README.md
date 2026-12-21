# OE6 · Evidencias complementarias del apartado 4.3.3
**Version 1.0.0** · InterWallets · 2026-12-20 · Rama `feature/oe6-resilience-evaluation`

---

## AI READING INSTRUCTION

Leé [SPEC] para conocer el alcance. [NOTE] resume los resultados. [BUG] identifica limitaciones observadas y [?] las decisiones pendientes.

## 1. Qué evidencia usar

**[SPEC]**
La evaluación de saldos se apoya en la [calibración](../2026-12-20-0111-4dd0e84a/run-record.md), las [92 celdas finales](../2026-12-20-1807-8972d8f/run-record.md) y las comprobaciones adicionales de esta carpeta, ejecutadas sobre `ae9feb6`. Los ensayos adicionales se mantienen separados de las 3.384 consultas de 3B. La rama usa Sim-A y Sim-B en local. No se modificó el producto ni se integraron ramas.

**[NOTE]**
El documento compartido, versión 19.0 consultada en lectura, ya incluye 4.3.3. Describe la ejecución interrumpida del 18 de diciembre, con 9 de 92 combinaciones, y una verificación anterior. Para una revisión posterior del TFM conviene mantener la incidencia como antecedente y distinguirla de la serie del 20 de diciembre.

| Lugar del TFM | Cambio sustentado por la evidencia |
| --- | --- |
| 4.3.3 y Tabla 31 | Presentar las tres repeticiones ordinarias, los cinco ensayos E6 por perfil, los límites fijados antes de la serie y la comparación por escenario. Las 72 celdas ordinarias y 20 recuperaciones quedaron dentro de los límites locales |
| Anexo C.4, Tablas C.2–C.6 | Verificar perfiles, tamaños y reglas E7/E8. Sustituir los denominadores históricos en los resultados actuales. Usar las [112 filas por fase](../2026-12-20-1807-8972d8f/observations.csv) y las [diferencias emparejadas](../2026-12-20-1807-8972d8f/differences.csv) |
| Tabla C.7 | Contrastar el dictamen de 3B con los límites de interfaz, trazas, eventos y gateway indicados abajo. Mantener RNF-21 sin conclusión sobre concurrencia |
| Conclusiones de OE6 | Ya se completaron las repeticiones y se verificó la exclusión de datos antiguos. Sigue sin existir una presentación específica de la respuesta incompleta. Evitar generalizar los resultados a transferencias, Sim-C o producción |

### Revisión de ramas

**[NOTE]**
La [PR 59](https://github.com/tfe-interwallets/interwallets/pull/59) quedó integrada en `origin/main` (`40bd0db`) antes de publicar las evidencias de 3A y 3B. El checkout principal local seguía en `9c440af`. Los scripts de resiliencia coinciden con main. Entre `4dd0e84` y `40bd0db` difieren 21 archivos del trabajo de Sim-C, incluidos adaptadores, consentimiento y billeteras. La rama evaluada no incluye esos cambios.

Las PR abiertas al revisar GitHub eran [58](https://github.com/tfe-interwallets/interwallets/pull/58) (exposición de Actuator y cabeceras), [50](https://github.com/tfe-interwallets/interwallets/pull/50) (enmascaramiento de referencias en auditoría) y [43](https://github.com/tfe-interwallets/interwallets/pull/43) (reorganización del monorepo). La 50 amplía la clase de prueba de auditoría y conserva el caso de deduplicación. La rama `tests/add-gateway-tests` incluye pruebas de seguridad y límites de tasa. No se encontró otra serie posterior de OE6 en el historial de resultados revisado. Al integrar en el futuro, aislar los commits de evidencias para no revertir cambios de Sim-C.

## 2. Interfaz y actualización

**[SPEC]**
Se capturaron respuestas reales del gateway local con el perfil baseline. En una copia temporal de la web se montó el componente original `BalancesView` en Next.js con su CSS. Playwright interceptó solo la lectura de saldos del BFF y reprodujo los JSON capturados en Chrome. Se usó el botón Actualizar para pasar al caso siguiente. Se comprobó el componente sin validar el inicio de sesión ni la cadena web autenticada de extremo a extremo. [Texto de escritorio](interface.json) y [fechas del DOM móvil](mobile.json).

| Condición | Respuesta | Escritorio | Móvil | Resultado observado |
| --- | --- | --- | --- | --- |
| E1 | [JSON](healthy.json) | [Vista](healthy.png) | [Vista](mobile-healthy.png) | Dos proveedores y cuatro totales |
| E5 | [JSON](down.json) | [Vista](down.png) | [Vista](mobile-down.png) | A disponible, B sin respuesta, importes desconocidos y USD parcial |
| Restablecimiento | [JSON](restored.json) | [Vista](restored.png) | [Vista](mobile-restored.png) | Se anuncia la recuperación de B y vuelven los cuatro totales |
| E7 | [JSON](stale.json) | [Vista](stale.png) | [Vista](mobile-stale.png) | Dos marcas de dato antiguo y consulta parcial. Solo se suman los saldos vigentes de A |
| E8 | [JSON](incomplete.json) | [Vista](incomplete.png) | [Vista](mobile-incomplete.png) | Importes desconocidos, sin ceros inventados. Mismo mensaje que E5 |

**[NOTE]**
- **RF-18 y RNF-13.** En E7 se conservaron por cuenta las fechas e importes antiguos. Los dos totales disponibles de A son completos por moneda y tipo porque los de B son contables. El estado global indica una de dos billeteras y consulta parcial. Así se cumple la [regla de antigüedad](../../../plans/oe6-resilience-protocol.md) para esta semilla.
- **RF-19.** En móvil, al actualizar desde la [captura inicial](mobile-preflight.png) se pasó de 17:01 a 17:02. El atributo `datetime` cambió de 20:01:42 a 20:02:05 UTC y coincidió con `consultedAt` en los seis casos. Es la fecha de consulta. La fecha de origen de cada saldo puede permanecer igual. Se reprodujeron las muestras en orden de prueba, con la recuperación después de E5, sin inferir una frecuencia automática.
- **RF-17.** Las pruebas de Transferencias distinguieron `unsupported_provider` y `balance_unavailable` mediante mensajes específicos. La cobertura es parcial. No se ejercitó en Saldos una capacidad no admitida ni se verificó el contrato de todas las operaciones.

**[BUG]**
**RF-44 queda parcial.** E5 y E8 se presentan como «Simulador B no respondió». Las dos capturas de escritorio son idénticas byte a byte. En ambos JSON el estado consolidado es `unavailable` y los importes de B son nulos. La interfaz no recibe la causa diferenciada. Para mostrar una leyenda específica hace falta preservar esa distinción en el contrato y en la web.

## 3. Coste de la pasarela

**[NOTE]**
Se realizaron cinco pares de calentamiento y [30 pares medidos](gateway.csv) en E1 con baseline, con exportación de trazas desactivada. Misma identidad sintética con permiso de lectura, ruta `/api/queries/balances`, datos, cliente y equipo. Se alternó qué ruta se consultaba primero, con 150 ms de pausa entre peticiones. Se midió desde antes de abrir la solicitud hasta terminar de leer el cuerpo. Todas las respuestas medidas fueron completas y coincidieron con los totales de referencia.

| Recorrido | n | Mediana (ms) | P95 (ms) |
| --- | ---: | ---: | ---: |
| Gateway local, puerto 8080 | 30 | 38,32 | 46,63 |
| Consultas directo, puerto 8085 | 30 | 29,28 | 32,97 |
| Diferencia por par, gateway menos directo | 30 | 9,94 | 15,66 |

La diferencia se calculó antes de resumir, con interpolación lineal. Varió entre −14,78 y 35,44 ms. Es una estimación local que incluye variaciones de planificación, conexiones y red. No se utilizó para recalibrar L. **RNF-20 queda parcial**. La comparación directa cubre consultas sanas de referencia. El [piloto de transferencias](../../../implementation/transfer-ms-build1/transfer-evidence.md) usa un proveedor en memoria y no mide el recorrido completo por gateway.

## 4. Eventos y reintentos

**[NOTE]**
Los [57 casos ejecutados](checks.csv) pasaron. Son 44 de web y 13 de backend, incluidos los ocho de clientes de consultas y los cuatro del adaptador resiliente.

- **RF-42.** `TransferAuditTests.deduplicatesOutOfOrderEvents` entregó al consumidor la secuencia 3, 1, 3, 2 y copias con origen distinto. PostgreSQL conservó exactamente las secuencias 1, 2 y 3 al ordenar por número. Se rechazó el borrado. Se verificó el efecto persistido en auditoría con invocación directa del consumidor. Quedan fuera la entrega real por Kafka y el orden de llegada al broker.
- **RNF-17 y RNF-18.** `ResilientProviderAdapterTests` verificó los límites de lectura, la ausencia de reintentos de escritura y la apertura, rechazo y paso a semiabierto. Esto complementa los contadores por endpoint de 3B.

## 5. Trazabilidad y diagnóstico

**[NOTE]**
Con exportación OTLP habilitada se ensayó [una consulta sana y una con B caído por perfil](requests.jsonl). En las ocho se envió `traceparent` y se capturó también `X-Correlation-Id` de la respuesta. Se registraron cuatro completas y cuatro parciales. En un [intento previo](startup.jsonl) la primera consulta fue completa y la segunda devolvió HTTP 503 tras la recreación de servicios. El archivo contiene solo la primera, ya que el cliente interrumpió la lectura ante el error. Se repitió el par de baseline tras estabilizar el entorno. La causa del 503 no quedó demostrada.

Los [104 registros de trazas](spans.csv) distinguen dos formas de asociación.

| Asociación | Registros | Interpretación |
| --- | ---: | --- |
| `trace` | 24 | En los ocho casos el gateway y query-service compartieron el identificador enviado. Cada petición produjo dos registros de gateway y uno de consultas |
| `time_only` | 80 | En las mismas ventanas se observaron consentimiento, integración y ambos simuladores con otros identificadores. Sim-B registró dos GET por consulta sana y 2, 6, 2 y 6 durante la caída para baseline, retry, cb y full |

**[BUG]**
**RF-46 y RNF-30 siguen parciales.** Ninguna de las ocho trazas permite seguir por el mismo identificador todo el recorrido hasta el proveedor. El identificador de correlación devuelto por el gateway difiere del identificador de traza. Los tests de clientes acreditan el reenvío de cabeceras en llamadas controladas. Eso no acredita que todos los servicios registren y propaguen el contexto de trazado. **RF-47** cuenta con tiempos, resultados, intentos, recuperación y exportación de muestras. No hay trazas retrospectivas de toda la matriz.

**[?]**
Para una comprobación posterior, revisar la creación de clientes HTTP y la propagación de contexto en las lecturas paralelas. Repetir los ocho casos tras cualquier corrección y exigir vínculos verificables hasta cada simulador. En E8 acordar una causa específica de respuesta incompleta y el mensaje correspondiente. Mantener separado el ensayo de tiempos de transferencia por gateway. Estas tareas exceden el cierre documental de las mediciones de saldos.

## 6. Reproducción

**[SPEC]**
Consultar el [método de prueba](method.md) para los comandos, los datos de partida, la captura de la interfaz y el alcance de las trazas.
