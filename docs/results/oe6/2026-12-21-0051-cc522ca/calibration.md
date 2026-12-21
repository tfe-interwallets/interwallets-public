# Calibración con tres proveedores

**[SPEC]** Se aplica el [protocolo OE6](../../../plans/oe6-resilience-protocol.md) con los dos saldos vigentes de C incluidos en todos los escenarios. La fecha sintética de C usa el día de Buenos Aires antes de cada celda. En E7 se esperan tres totales disponibles vigentes, sin los dos saldos contables vencidos de B. En E8 se mantiene la exigencia del evaluador de main de recibir `incomplete_response`.

**[NOTE]** Antes de la fase final se contrastaron las 28 celdas, 140 calentamientos y 474 consultas. Las 40 consultas E1 fueron completas correctas. Los P95 por perfil constan en [thresholds.json](thresholds.json). H vale 76 ms, L vale 3576 ms y R vale 3,576 s sin circuito y 33,576 s con circuito. El mayor P95 ordinario del piloto fue 3523,51 ms.

**[BUG]** Revisión de [STOP](piloto/alarms.json). En E8 full, consultas 1 a 5, dos lecturas de B y parcial correcta. En las consultas 6 a 10 hay cero lecturas, B no disponible y motivo nulo en el contraste, con circuito abierto. Sin ceros ficticios ni discrepancias de importes. Se mantienen las cinco incorrectas según el evaluador. No hay indicios de invalidez del entorno, 401, 429 o renovación de token. La alarma no impide medir y se continúa sin cambiar el criterio ni descartar observaciones.
