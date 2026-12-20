# Protocolo experimental de resiliencia de InterWallets (OE6)
**Version 1.0.0** · InterWallets · 2026-12-20 · Preparado para el piloto

---

## AI READING INSTRUCTION

Leé [SPEC] y [BUG] para ejecutar y evaluar la serie. Usá [NOTE] como contexto y tratá [?] como pendiente de verificación.

---

## 1. Pregunta y alcance

**[SPEC]**
¿Qué cambia al activar los reintentos, el interruptor de circuito (CB) o ambos cuando falla Sim-B? Comparar cada perfil con `baseline` en disponibilidad de Sim-A, exactitud de saldos, latencia, llamadas adicionales a Sim-B y recuperación.

- Fuente de alcance: *Documento Final.docx* de InterWallets, revisión consultada el 20 de diciembre de 2026, OE6, §3.3.6, tabla 5, §4.1.5.3, matriz de trazabilidad y limitaciones. Los resultados alimentarán el §4.3.3.
- Caso de uso: consulta autenticada `GET /api/queries/balances` desde un cliente secuencial, a través del gateway, con dos proveedores vinculados. Una observación es una consulta lógica, aunque produzca varias llamadas internas.
- Unidad de comparación: una celda identifica fase, escenario, perfil y repetición. Separar el piloto de la serie final. Conservar los incumplimientos y los costes junto a las mejoras.
- Versión de partida: `0666cf6` de la PR #59. Registrar el SHA completo realmente construido en la [ficha de la serie](oe6-run-record.md). No mezclar la [serie histórica incompleta](../results/oe6/2026-12-18/environment.md) con mediciones nuevas.

**[NOTE]**
El TFM exige fijar los criterios antes de medir y concretar los umbrales de rendimiento después del piloto. Las reglas numéricas de este protocolo son decisiones experimentales del proyecto. No constituyen niveles de servicio de producción ni resultados ya medidos.

## 2. Condiciones de comparación

**[SPEC]**
Usar la [guía de ejecución](../../scripts/resilience/README.md) y el [Compose aislado](../../scripts/resilience/compose.resilience.yml). En todas las celdas mantener el mismo equipo, recursos asignados, versiones, datos, permisos, red local, cliente, pausas y configuración del gateway.

| Perfil | Máximo por lectura elegible | Ventana / mínimo del CB | Umbral de fallo | Llamadas en semiabierto |
| --- | ---: | --- | ---: | ---: |
| `baseline` | 1 | 1.000 / 1.000 | 100 % | 5 |
| `retry` | 3 | 1.000 / 1.000 | 100 % | 5 |
| `cb` | 1 | 20 / 10 | 50 % | 3 |
| `full` | 3 | 20 / 10 | 50 % | 3 |

- El CB de integración es independiente por proveedor. Permanece abierto 30 s. En `baseline` y `retry` se espera que permanezca cerrado durante la celda. Comprobarlo en vez de suponerlo.
- En `retry` y `full` las esperas son 300 y 600 ms. Los reintentos se aplican a lecturas elegibles. Verificar el límite por llamada y comprobar por separado que una escritura no se reintenta.
- Proveedor: conexión 1 s y lectura 2 s. Servicio de consultas: presupuesto de 3,5 s y antigüedad máxima de 24 h. Gateway: límite de 5 s, CB de ventana 20, mínimo 10, umbral 50 % y apertura de 10 s. Cliente: espera máxima configurada de 10 s.
- Limitación del gateway en este entorno: reposición de 50 solicitudes/s y ráfaga de 100 frente a 20/40 del despliegue de referencia. Un cliente, sin solicitudes simultáneas. Esperar 150 ms **después** de cada observación ordinaria. La tasa efectiva depende de la latencia.
- Verificar la configuración efectiva antes del piloto y ratificarla en la ficha. Si se ajustan tiempos, reintentos, antigüedad o recursos, documentar la razón y repetir el piloto con la nueva configuración antes de fijar los límites finales.

**[NOTE]**
La referencia conserva las protecciones comunes del gateway. Solo varían los mecanismos de integración. E4 usa una probabilidad por petición al simulador y no garantiza secuencias de fallo idénticas entre perfiles.

## 3. Datos esperados y reglas de corrección

**[SPEC]**
Contrastar cada cuenta con la [semilla del ejecutor](../../scripts/resilience/run_resilience.py). Las referencias externas identifican los datos sintéticos. La API puede devolver identificadores internos distintos.

| Proveedor | Cuenta de origen | Moneda | Tipo de saldo | Centavos |
| --- | --- | --- | --- | ---: |
| Sim-A | A-0001 | ARS | AVAILABLE | 125075 |
| Sim-A | A-0002 | USD | AVAILABLE | 48000 |
| Sim-B | B10001 | USD | LEDGER | 987654 |
| Sim-B | B10002 | EUR | LEDGER | 125000 |

1. **Completa correcta.** HTTP 200, ambos proveedores disponibles, cuatro cuentas vigentes, importes y cuatro totales exactos. No mezclar disponible y contable, ni monedas.
2. **Parcial correcta por indisponibilidad.** Mantener las dos cuentas de Sim-A. Identificar Sim-B como `unavailable`, conservar sus importes conocidos y representar cada importe ausente con `null`. Si se desconoce su tipo, marcar como incompletos los totales existentes de esa moneda. En caída completa de B quedan ARS disponible completo y USD disponible parcial.
3. **Parcial correcta por antigüedad.** En E7 conservar los dos importes de B, su fecha y `stale=true`. Solo quedan los dos totales vigentes de A, ambos completos por tipo y moneda. La consulta global es parcial. Un grupo sin importes vigentes se omite. Si hay importes vigentes y antiguos del mismo tipo y moneda, sumar solo los vigentes y marcar `complete=false`.
4. **Incorrecta.** Rechazar cualquier respuesta que contradiga estas reglas, aunque sea rápida. Un cero inventado, una suma engañosa, una cuenta duplicada, un importe falso o un dato antiguo tratado como vigente bastan para incumplir RNF-13.
5. **Fallida.** Registrar toda consulta sin respuesta utilizable por error del sistema o tiempo agotado. Distinguirla de una respuesta con datos incorrectos y de una interferencia del entorno de medición.

**[NOTE]**
La columna `valores_correctos` compara también la presencia de B con la semilla completa. Puede ser falsa en una degradación válida. Verificar el estado, los campos nulos y los totales con la respuesta contrastada. Una etiqueta `parcial` por sí sola no acredita RF-18.

## 4. Matriz y expectativas

**[SPEC]**
Inyectar una sola condición en Sim-B después del calentamiento. En E1–E6 ejecutar los cuatro perfiles. En E7 y E8 comparar únicamente `baseline` y `full` para comprobar ambos extremos de configuración.

| Caso | Condición | Resultado exigido en cada repetición | Evidencia específica |
| --- | --- | --- | --- |
| E1 | Sin fallo | 100 % completas correctas. Dos lecturas de saldo de B por consulta y ninguna adicional | CSV, semilla y contadores |
| E2 | Demora de 1.500 ms | 100 % completas correctas dentro del límite de rendimiento | P50, P95 y estados de ambos proveedores |
| E3 | Demora de 2.500 ms | 100 % parciales correctas. La demora supera el límite de lectura. A sigue disponible | CSV, tiempos, estado de B y CB |
| E4 | Fallo transitorio de probabilidad 0,30 | Cada consulta conserva A y es completa o parcial correcta. Comparar la fracción completa y el coste de los reintentos | Conteos por resultado y llamadas por endpoint |
| E5 | `down=true` sostenido | 100 % parciales correctas. En `cb` y `full` comprobar la interrupción efectiva de llamadas a B | Transición a `OPEN` y al menos una consulta sin llamadas de saldo a B durante la apertura |
| E6 | Caída seguida de `down=false` | Durante la caída, parciales correctas. Tras el restablecimiento, medir hasta la primera completa correcta y vigente. A permanece disponible | Fases, sondeos, tiempo de recuperación y eventos de CB |
| E7 | `staleData=true` | 100 % parciales correctas por antigüedad según la regla 3 del apartado 3 | Respuesta de contraste, dos marcas de antigüedad y totales de A |
| E8 | `incomplete=true` | 100 % parciales correctas. La ausencia de `ledger_minor` nunca se convierte en cero ni en saldo vigente | Respuesta incompleta de B y respuesta consolidada |

- E4: no exigir un 30 % de consultas parciales. La inyección afecta a peticiones individuales. Si no hay evidencia de que ocurrió algún fallo, declarar inconclusa la comparación de reintentos y conservar la serie.
- E5 y E6: comprobar que el circuito observado pertenece a Sim-B. Una caída del gateway o un contador ausente no demuestran que el CB haya protegido al proveedor. Si el registro de eventos se truncó, completar con trazas o declarar ese mecanismo sin verificar.
- E8: el contrato actual comunica indisponibilidad. Registrar como limitación que el usuario no distingue una respuesta malformada de una caída.

| Fase | Celdas ordinarias | Consultas ordinarias | Celdas E6 | Consultas durante la caída E6 | Total de celdas |
| --- | ---: | ---: | ---: | ---: | ---: |
| Piloto | 24 × 1 | 240 | 4 × 1 | 40 | 28 |
| Final | 24 × 3 | 2.160 | 4 × 5 | 200 | 92 |

**[NOTE]**
Las cifras excluyen las sondas de disponibilidad, las cinco consultas de calentamiento por celda y los sondeos variables de recuperación. La fase final tiene 2.360 consultas previstas más los sondeos. El piloto y la serie final no se suman para calcular resultados.

## 5. Secuencia de ejecución

**[SPEC]**
1. Crear una carpeta nueva para la serie y completar la [ficha de ejecución](oe6-run-record.md). Confirmar el código sin cambios locales, los identificadores de imagen, los recursos, el reloj UTC, el usuario sintético con permisos de lectura y las cuatro cuentas vinculadas. Excluir credenciales, encabezados de autorización y tokens de cualquier evidencia.
2. Verificar la respuesta normal y los estados de los servicios. Comprobar las cuatro cuentas y guardar el contraste saneado fuera de la muestra. Registrar cualquier diferencia frente a la semilla antes de continuar.
3. Seguir el orden del [ejecutor](../../scripts/resilience/run_matrix.py) por repetición, perfil (`baseline`, `retry`, `cb`, `full`) y escenario ascendente. Registrar las horas de inicio y fin. El orden es fijo, por lo que puede haber deriva temporal.
4. Al cambiar de perfil, recrear integración y gateway. Entre celdas del mismo perfil, reiniciarlos. Esperar disponibilidad y registro en Eureka, reiniciar ambos simuladores y comprobar la consulta a través del gateway. Excluir cinco consultas sanas de calentamiento. Tomar las diferencias de contadores desde el final del calentamiento.
5. Aplicar la condición, ejecutar la celda y conservar CSV, estado y eventos del CB, configuración del simulador, reinicios, consumo de recursos y registro de ejecución. Mantener el mismo método de captura en todos los perfiles.
6. En E6 realizar diez consultas con B caído, confirmar `down=false` e iniciar el reloj monotónico al volver la llamada de control. Consultar inmediatamente y esperar 250 ms entre intentos hasta recuperar o alcanzar la ventana de 90 s. El tiempo registrado incluye la lectura de contadores posterior a la respuesta.
7. Cerrar primero las 28 celdas del piloto. Ejecutar las comprobaciones de la guía y revisar las evidencias de los apartados 6 a 8. Completar la ficha con los límites calculados y dejar constancia de la fecha UTC antes de comenzar las 92 celdas finales en otra carpeta.
8. Si se interrumpe una celda por una causa externa, archivar el intento con su causa y repetir la celda íntegra bajo las mismas condiciones. Antes de reanudar, preservar las celdas E6, que vuelven a ejecutarse. El filtro `--only` selecciona perfiles o escenarios, no repeticiones. Reejecutar en otra carpeta si pueden sobrescribirse repeticiones válidas e identificar en la ficha la primera ejecución válida de cada celda.

## 6. Criterios de aceptación

**[SPEC]**
Separar la validez de la medición del cumplimiento del producto. Aplicar los criterios a cada repetición válida y publicar por separado las que incumplan algún criterio.

| Criterio | Regla de decisión | Evidencia |
| --- | --- | --- |
| Corrección · RF-18, RNF-13 | Cero respuestas incorrectas. Cumplir el resultado de cada escenario del apartado 4 | Datos de origen, respuesta, CSV y pruebas de regresión |
| Continuidad · RNF-14, RNF-15, RNF-19 | En el 100 % de las consultas medidas, incluidos los sondeos reales de E6, mantener las dos cuentas correctas de A. Cero consultas fallidas atribuibles al sistema | `sim_a_presente_correcto`, estado de A y registros por operación |
| Fallos controlados · RF-39, RNF-16 | Comprobar la condición efectiva y los tiempos de espera finitos. Contrastar E2 y E3 en el mismo perfil | Configuración efectiva, controles y tiempos |
| Intentos · RNF-17 | Como máximo 1 intento por lectura en `baseline` y `cb`, y 3 en `retry` y `full`. No reintentar escrituras en este adaptador | Diferencias por endpoint, trazas y `ResilientProviderAdapterTests` |
| Aislamiento · RNF-18 | En E5, `cb` y `full` deben abrir el circuito de B y suprimir llamadas. En E6 verificar la reanudación de lecturas. `baseline` y `retry` permanecen cerrados | Eventos de B, llamadas evitadas, primer resultado completo |
| Rendimiento · RF-47, RNF-20 | En cada celda ordinaria, P95 de la consulta ≤ L. Informar también mediana, tamaño de muestra y proporciones | CSV por repetición y ficha cerrada |
| Recuperación · RNF-22 | En cada uno de los cinco ensayos finales por perfil, recuperar dentro de R y observar datos vigentes. Informar los cinco valores, incluso los incumplimientos | Fases de E6, `recovery_elapsed_s` y CB |

### 6.1. Calibración anterior a la fase final

**[SPEC]**
Los límites siguientes se calculan con el piloto nuevo, sin consultar resultados finales. Usar un único margen para todos los perfiles.

1. Verificar cuatro celdas E1 válidas, con diez respuestas completas correctas cada una. Calcular el P95 sin redondear de cada celda. Sea **H** el mayor de los cuatro P95, redondeado hacia arriba al milisegundo.
2. Fijar **L = mínimo(5.000, 3.500 + H) ms**. Los 3.500 ms corresponden al presupuesto de consultas. H reserva un margen empírico para una operación sana de extremo a extremo. Los 5.000 ms son el límite configurado del gateway.
3. Fijar **R = L / 1.000 s** en `baseline` y `retry`. En `cb` y `full`, **R = 30 + L / 1.000 s** para contemplar una apertura completa y una consulta posterior. Los 90 s son el límite de observación. Una recuperación después de R pero dentro de esos 90 s se registra como tardía.
4. Revisar el piloto completo, documentar desviaciones y registrar H, L y R antes de la fase final. Si la referencia sana no es estable o la configuración cambia, conservar el piloto, investigar y emitir otra ficha. No ampliar límites para convertir un incumplimiento en éxito.

**[NOTE]**
El 100 % de continuidad es una exigencia de conservación de los datos sanos en esta muestra controlada. H representa el coste de una consulta sana completa y no estima por separado la sobrecarga del gateway. Los límites son criterios locales de comparación y la muestra piloto es pequeña.

**[?]**
Los valores numéricos definitivos de H, L y R dependen del piloto de la versión corregida. La [serie del 18 de diciembre](../results/oe6/2026-12-18/summary.md) no permite fijarlos de manera comparable para los cuatro perfiles.

## 7. Validez, incidencias y evidencia insuficiente

**[SPEC]**
- Verificar las combinaciones esperadas, unicidad de fase/escenario/perfil/repetición, SHA, orden de observación, tamaños, CSV legibles y archivos del CB. Comprobar los diez registros de caída de E6 por separado.
- Invalidar la celda por mezcla de versiones, inyección equivocada, interrupción externa, datos de partida erróneos, 401, 429 del entorno de evaluación o `token_refreshed=True`. Revisar este último campo en `detalle` aunque el HTTP final sea 200. Anotar el intento y su causa antes de repetirlo.
- Conservar un fallo real del producto, un reinicio provocado por la prueba, una respuesta incorrecta o una recuperación tardía como incumplimientos. Si una alarma impide seguir, conservar las celdas previas y marcar las restantes como pendientes.
- Si faltan contadores, eventos o respuestas de contraste, dejar sin verificar el criterio afectado. No sustituir datos ausentes por cero ni descartar las observaciones válidas de otras métricas.
- Archivar resultados por fase. Revisar cada `STOP` de `check_alarms.py` antes de continuar. La ausencia de alarmas no comprueba que existan todas las celdas ni que se satisfagan todos los criterios.

**[NOTE]**
El CSV actual conserva clasificaciones y detalles, pero no contiene el cuerpo completo de cada respuesta ni un identificador de correlación por consulta. Para acreditar los campos de RF-18 y la trazabilidad, recoger en la ejecución respuestas saneadas o verificaciones equivalentes y registros correlacionados. Si solo se dispone de muestras, limitar la afirmación a esas muestras.

## 8. Cálculo y presentación para el apartado 4.3.3

**[SPEC]**
- **Denominador.** Por celda, usar todas las consultas lógicas reales de la fase correspondiente. Informar por separado completas correctas, parciales correctas, fallidas e incorrectas. Cada proporción es `100 × conteo / n`. Las cuatro categorías son excluyentes. Fuera de E7, tratar `completa_dato_antiguo` como incorrecta si la semilla vigente estaba confirmada, e investigar la causa. Desglosar E7 de las parciales por indisponibilidad.
- **Latencia.** Usar `latencia_ms` desde el cliente a través del gateway, incluidos los fallos con duración medida. Separar adicionalmente las respuestas útiles. Ordenar las duraciones e interpolar linealmente en el índice `(n − 1) × p` con base cero, para p = 0,50 y 0,95. Comparar sin redondear y mostrar dos decimales.
- **Intentos.** Contar solo las claves `GET` de saldo que terminan en `/balance` en `intentos_b_por_endpoint_delta`. Por consulta sumar sus incrementos. Para intentos adicionales sumar `máximo(0, incremento − 1)` por endpoint. Un circuito abierto puede evitar llamadas. No interpretar ausencia de datos como llamada evitada. Si hay solicitudes tardías entre observaciones, contrastar con las trazas antes de atribuir excesos a una operación.
- **Recuperación.** Separar `outage` de `recovery`. Resumir por perfil los tiempos hasta la primera completa correcta con n, mediana, P95 y rango. Registrar los casos sin éxito como «sin recuperación observada en 90 s» y dar su número. La fila final sin latencia es un marcador, no un sondeo. Excluirla de los conteos y no asignarle una duración de 90 s. Informar cuántos ensayos recuperaron antes de resumir solo los tiempos observados.
- **Comparación.** Emparejar cada repetición con `baseline` del mismo escenario. Restar perfil menos referencia en puntos porcentuales de completas, milisegundos de P95, llamadas medias y segundos de recuperación. Mostrar las diferencias por repetición y su mediana. No equiparar más rapidez con mejor resultado si se pierde información.
- **Dictamen.** Usar «cumple», «incumple», «sin verificar» o «no aplica» por requisito, perfil y escenario. Un fallo observado prevalece sobre resultados favorables de otras repeticiones. Declarar una comparación incompleta si falta evidencia. Una evaluación completa puede demostrar que un perfil incumple.

**[NOTE]**
El resumen automático agrupa internamente por repetición, pero su columna `reps` indica la cantidad de repeticiones y no el identificador de cada una. Usar `repeticion` del CSV para reconstruir la tabla. En E6 prevalece la regla de vigencia del protocolo aunque el ejecutor también cierre el sondeo ante `completa_dato_antiguo`.

## 9. Límites de la evidencia

**[SPEC]**
| Aspecto | Alcance y comprobación complementaria |
| --- | --- |
| RF-17, RF-18 | Contrastar en la interfaz función no admitida frente a indisponibilidad temporal, identificación de B, importes desconocidos, antigüedad y sumas parciales. Guardar capturas saneadas y el resultado de las pruebas web. |
| RF-46, RNF-30 | Para una consulta sana y otra degradada por perfil, reconstruir por identificador el recorrido gateway → consultas → integración → proveedor y localizar el origen del fallo. Registrar las lagunas. |
| RNF-20 | La matriz mide consultas a través del gateway. Para aislar su coste se necesitan mediciones emparejadas con acceso directo equivalente y autorizado. Los tiempos de transferencia requieren su propia serie. Mantener el requisito parcial mientras falte evidencia. |
| RNF-21 | Informar la amplificación observada en serie. El TFM excluye las pruebas de carga. El comportamiento concurrente y ante saturación queda sin verificar. |
| RF-42 y §3.3.6 | El recorrido de saldos es síncrono y este entorno excluye Kafka. En recorridos que procesan eventos contrastar repetición y desorden con el estado final y ausencia de efectos duplicados en su propia evidencia. |
| Otros recorridos | No generalizar a movimientos, transferencias, fallos simultáneos, proveedores comerciales ni producción. El caso de Sim-C del §4.3.4 es evidencia complementaria de extensibilidad. |

## 10. Historial

**[NOTE]**
- 1.0.0 · Definición de la matriz OE6, criterios de aceptación, calibración y límites de la evidencia.
