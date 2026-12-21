# OE6 · Etapa 4 · Regresión y cierre de evidencias

**Version 1.0.0** · InterWallets · 2026-12-20 · `feature/oe6-resilience-evaluation`

---

## AI READING INSTRUCTION

Leé [SPEC] para reproducir la verificación y [NOTE] para interpretar los resultados. [BUG] registra incidencias y [?] límites pendientes.

## 1. Alcance para el apartado 4.3.3

**[NOTE]**
Esta comprobación actualiza los tres puntos de las [evidencias complementarias](../2026-12-20-extra-ae9feb6/README.md). La [matriz de 92 celdas](../2026-12-20-1807-8972d8f/run-record.md) conserva su versión y sus resultados originales. La etapa 4 incluye cambios funcionales y de instrumentación posteriores. No sumar las muestras ni trasladar automáticamente el dictamen de rendimiento a la nueva versión.

| Etapa | Cambio | Evidencia |
| --- | --- | --- |
| 4A · `685a972` | Se distingue una respuesta incompleta de una indisponibilidad | RF-44 verificado para E5 y E8 de Saldos. Se mantienen las reglas de RF-18 y RNF-13 |
| 4B · `b9cffb8` | Se propaga el contexto de observación de las consultas paralelas y se instrumentan los clientes HTTP | RF-46 y RNF-30 comprobados por identificador de traza en los ocho casos muestreados |
| 4C · `861a28a` | Se mide la confirmación de transferencias por la ruta integrada | RNF-20 tiene tiempos de consulta y transferencia con gateway. En transferencias no se aisló el coste exclusivo de la pasarela |
| 4D | Se refuerza la clasificación de E8 y se comprueban los datos registrados | 48 observaciones de regresión, ocho consultas de trazabilidad adicionales y seis transferencias sintéticas |

## 2. Respuesta incompleta y regresión de saldos

**[SPEC]**
Se usó el [Compose aislado](../../../../scripts/resilience/compose.resilience.yml) y el [método anterior](../2026-12-20-extra-ae9feb6/method.md) con exportación OTLP activa, permisos de lectura, cuentas sintéticas y los mismos controles de Sim-B. Por perfil se comprobó disponibilidad, se hicieron cinco calentamientos completos y diez consultas E1 con pausas de 150 ms. Se probó una caída E5 en cada perfil y se añadieron E7 y E8 antes de E5 en baseline y full. Se restauró el simulador entre condiciones. Los JSON por perfil y escenario conservan la primera respuesta de cada grupo.

**[NOTE]**
Las [48 consultas](regression.csv) produjeron 40 completas y 8 parciales correctas, con los dos saldos de A presentes. En E8 se conservaron `status=unavailable`, los importes nulos y el total parcial de USD. El campo opcional `reason=incomplete_response` diferencia el fallo de la caída de E5. El verificador rechaza una respuesta E8 sin causa explícita o con un cero inventado. E7 mantuvo los importes antiguos fuera de los totales.

| Caso | API baseline | API full | Escritorio 1.440 px | Móvil 390 px |
| --- | --- | --- | --- | --- |
| E5 | [Caída](baseline-E5.json) | [Caída](full-E5.json) | [Sin respuesta](E5-1440.png) | [Sin respuesta](E5-390.png) |
| E8 | [Incompleta](baseline-E8.json) | [Incompleta](full-E8.json) | [Información incompleta](E8-1440.png) | [Información incompleta](E8-390.png) |

En una copia temporal de Next.js se montó `BalancesView` con sus componentes y estilos originales. Playwright reprodujo los JSON de baseline en la lectura del BFF, primero E1 y luego E5, E8 y E7 mediante Actualizar en ambos tamaños. Se comprobó el texto específico para cada degradación. La captura del componente no verifica la autenticación de Saldos de extremo a extremo.

**[BUG]**
Un calentamiento de full no devolvió una respuesta completa. El intento se detuvo antes de registrar muestras del bloque. Se verificó una consulta completa y los circuitos de A y B cerrados con cero llamadas fallidas en ese momento. Se repitió el bloque completo. No se identificó una causa concluyente.

**[?]**
Los P95 de E1 fueron 49,87 ms en baseline, 103,29 ms en retry, 50,73 ms en cb y 256,64 ms en full. La exportación de trazas estaba activa y la construcción y el arranque del entorno de transferencias se solaparon con parte del ensayo. Por ello estas cifras sirven para diagnóstico. Para declarar umbrales de rendimiento de esta compilación se requiere un piloto aislado y la posterior serie final bajo condiciones comparables. Aquí no se repitieron E2, E3, E4 ni E6.

## 3. Trazabilidad distribuida

**[NOTE]**
Se utilizó `traceparent` en una consulta sana y una con Sim-B caído por perfil. Las [ocho solicitudes](requests.jsonl) dieron cuatro completas y cuatro parciales. Se recogieron [184 segmentos HTTP](spans.csv) con el identificador de traza de la solicitud correspondiente. En 8/8 casos aparecen gateway, consultas, consentimiento, integración y los dos simuladores. Se contaron dos lecturas en A por consulta. B recibió dos lecturas por consulta sana y, durante E5, dos con baseline y cb y seis con retry y full. Son consultas aisladas, sin exigir la apertura del circuito en una sola observación.

Antes solo se podían vincular por tiempo los segmentos posteriores a consultas. Ahora se enlazan por `trace`. La cabecera `X-Correlation-Id` se conserva por separado en `correlation`. Para localizar el recorrido desde esa cabecera se utiliza la asociación registrada por el cliente. El receptor guardó únicamente operaciones HTTP GET y metadatos de traza. El campo `otel_status` no representa un estado HTTP. No se afirma cobertura de todos los recorridos del producto ni exportación permanente en producción.

## 4. Transferencias por gateway

**[SPEC]**
El [verificador](../../../../scripts/transfer/verify.ps1) levantó un proyecto local temporal con Keycloak y OTP empaquetado, web, BFF, gateway, microservicios, simuladores, PostgreSQL y Kafka. Se ejecutó el escenario All en Chrome. Se midió el POST original de confirmación desde `requestStart` hasta `responseEnd` de Chromium. Incluye la red y el procesamiento de la ruta integrada. Quedan fuera el ingreso del usuario, la revisión previa, el renderizado posterior, la auditoría asíncrona y la repetición idempotente. El ejecutor publica los tiempos solo después de validar las seis órdenes distintas y sus efectos.

**[NOTE]**
- [Seis confirmaciones](transfers.json) de 100 unidades monetarias en tres pares con ida y vuelta. Las seis completaron. Se comprobaron los cambios de saldo, un débito y un crédito por orden, comprobantes vinculados a movimientos y tres eventos correlacionados por orden. El reenvío con la misma clave devolvió la misma orden.
- Mediana de **583,85 ms**, P95 de **836,52 ms**, mínimo de 275,39 ms y máximo de 853,59 ms. Se usaron las seis muestras, incluida la primera. Se interpoló en la posición `(n − 1) × p`. El P95 está próximo al máximo por el tamaño muestral.
- No se duplicaron operaciones por una ruta directa. Un reenvío idempotente no ejecuta el mismo trabajo que una transferencia nueva. El [coste emparejado anterior](../2026-12-20-extra-ae9feb6/gateway.csv) se refiere exclusivamente a consultas. No se fijó un umbral de transferencia ni se midió carga concurrente.

## 5. Verificación

**[SPEC]**
Ejecutar desde la raíz con las dependencias del proyecto y un destino de medición nuevo. El último comando revisa la evidencia publicada sin levantar servicios.

```powershell
.\gradlew.bat :backend:integration-service:test :backend:query-service:test
pnpm exec vitest run --config apps/web/vitest.config.ts
python -m unittest discover -s scripts/resilience
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PackagedOtp -TimingsPath "$env:TEMP/oe6-$([guid]::NewGuid()).json"
python scripts/resilience/verify_stage4.py docs/results/oe6/2026-12-20-stage4
```

**[NOTE]**
Pasaron 44 pruebas del módulo integration-service, 56 de query-service, 170 de web y 7 del ejecutor Python. También se construyó la web en Docker y se comprobó el entorno de transferencias con salida 0. Los resultados se limitan al laboratorio local.
