# E3 · Verificación del ciclo de desarrollo seguro
**Version 1.1.0** · InterWallets · 22/12/2026

## 1. Dictamen

**[SPEC]**
OE4 sigue parcial. [E4](security-review.md) tiene evidencia local. Para E3 falta asociar los resultados a una misma versión y acreditar RNF-44 y RNF-45 del Documento Final v19.0. Ningún resultado revisado confirma un alto o crítico abierto. Tampoco se puede acreditar su ausencia en la entrega.

**[NOTE]**
La revisión inicial examinó registros de GitHub Actions y XML locales sobre main 3262d23, con adaptación de #50 y sin #58. Los PR #50 y #58 seguían abiertos. #61 se integró con otro SHA. La [repetición local](security-recheck.md) incorpora cambios de #58 y verifica el archivo de informes con una muestra sintética.

## 2. ASVS y pruebas de acceso

**[SPEC]**
La [matriz](asvs-matrix.csv) conserva ID y nivel mínimo de los 345 requisitos de [OWASP ASVS 5.0.0](https://github.com/OWASP/ASVS/tree/v5.0.0/5.0/en). Los niveles acumulados comprenden 70, 253 y 345 requisitos antes de resolver aplicabilidad. El enlace de cada fila lleva al capítulo original. La descripción breve identifica el caso local y debe contrastarse con el requisito completo.

| Clasificación propuesta | Filas | Interpretación |
|---|---:|---|
| Parcial local | 20 | Hay evidencia de un aspecto o recorrido concreto. |
| Antecedente histórico | 3 | La fuente corresponde a otra revisión. |
| Sin evaluar en la selección | 1 | Falta inventario de secretos críticos y calendario de rotación. |
| Por clasificar | 321 | Sin decisión de aplicabilidad. |

**[?]**
El equipo debe decidir si mantiene la propuesta L2 general y L3 en transferencias. Si se mantiene, evaluar todos los requisitos aplicables de esos niveles y justificar exclusiones por componente. Si se limita la afirmación a controles seleccionados por amenaza, reflejar esa decisión en método y conclusiones. Las 24 filas propuestas no acreditan un nivel ni constituyen una certificación.

**[NOTE]**
Se extrajeron [28 casos de seis suites](access-tests.csv) de los XML locales del 22/12, sin fallos, errores ni omisiones. Son un subconjunto de ejecuciones anteriores con distintas horas, incluidos controles y casos auxiliares. No sumarlos al total de regresión. QueryCrossUserTests acredita aislamiento de cuentas al alternar usuarios. JwtValidationTests cubre emisor incorrecto, audiencia ausente y expiración. OperationAuthorizationTests comprueba la operación y referencia autorizadas. Vincular también las pruebas de revocación, funciones por rol y acceso entre titulares a la versión entregada.

## 3. Informes por incremento

**[SPEC]**
El [registro de 12 trabajos](ci-evidence.csv) enlaza los resultados individuales de #50, #58 y #61. Esta muestra no demuestra la cobertura de todos los incrementos del TFM.

| Control | Evidencia en los tres PR | Pendiente |
|---|---|---|
| SonarQube | Compuerta superada en cada PR | Conservar condiciones, alcance de código nuevo y global, severidades, incidencias abiertas y revisión de puntos sensibles. |
| Dependency-Check | Cada registro declara cero vulnerabilidades | Recuperar informes originales si existen y asegurar publicación en la entrega. |
| OSV | 1064 paquetes del archivo pnpm-lock.yaml por ejecución, sin incidencias | Conservar resultado y revisión del archivo de bloqueo. |
| Gitleaks | Cero detecciones en 1, 1 y 3 commits respectivamente | Acreditar cobertura del repositorio y de los cambios de entrega. |

**[BUG]**
Los tres trabajos históricos de backend terminaron sin publicar el informe. Buscaban `build/reports/dependency-check-report.*` y permitían que faltaran archivos. El [flujo corregido](../../../../.github/workflows/dependency-check-back.yml) exige los tres formatos en la subcarpeta `dependency-check`. Falta comprobar la publicación real y conservar una copia saneada antes de los 30 días de retención.

**[NOTE]**
[Gradle](../../../../build.gradle.kts) define HTML, JSON, SARIF, umbral CVSS ≥ 7 y exclusión de grupos de prueba. El [archivo de excepciones](../../../../config/dependency-check/suppressions.xml) documenta una supresión de CVE-2026-54285 para OpenTelemetry Java hasta el 15/03/2027. Revisar su vigencia y conservar la justificación. Una repetición posterior debe conservar su propia fecha y revisión.

## 4. OWASP ZAP

**[SPEC]**
El [registro del trabajo](https://github.com/tfe-interwallets/interwallets/actions/runs/49960424525/job/153994057349) en main 1c3afd7 contiene la tabla de seis informes. Se comprobó la existencia del artefacto zap-reports. Se revisaron el resumen y las alertas del registro, sin inspección individual de los HTML o JSON. El [procedimiento](../../../../deploy/scripts/dast.sh) distingue web pasiva y cinco API autenticadas con un usuario a través del gateway. La cobertura no incluye automáticamente todos los roles o recorridos web privados.

| Informe | Altas | Medias | Bajas | Informativas |
|---|---:|---:|---:|---:|
| Web | 0 | 2 | 5 | 6 |
| Auditoría | 0 | 1 | 1 | 2 |
| Consentimiento | 0 | 0 | 1 | 2 |
| Integración | 0 | 1 | 1 | 2 |
| Consultas | 0 | 1 | 1 | 2 |
| Transferencias | 0 | 0 | 2 | 2 |
| **Suma por informe** | **0** | **5** | **11** | **16** |

**[NOTE]**
Las cinco medias corresponden a tres reglas. La suma conserva las apariciones por informe, sin deduplicar recursos. El [tratamiento de #58](https://github.com/tfe-interwallets/interwallets/blob/6886ea5/.zap/rules.tsv) sigue pendiente de comprobación sobre la versión conjunta.

| Regla | Observación | Criterio de cierre |
|---|---|---|
| 40042 | Tres informes señalan el mismo GET /actuator/health del gateway con 200 | Verificar contenido mínimo en los tres informes y documentar qué se permite exponer. |
| 10038 | CSP ausente en web | Implementar la política o documentar riesgo, mitigación, responsable y aceptación. Si sigue ausente, dejar abierta la desviación ASVS. |
| 10202 | Alerta CSRF en tres instancias web | Acreditar protección de origen y sesión en las acciones afectadas antes de justificar la exclusión. IGNORE solo cambia la clasificación. |
| 10037 | Cabecera X-Powered-By | Comprobar su retirada propuesta en #58. |
| 100000 | GET /api/transfers/accounts devolvió **503** | Corregir la referencia a 500 para esta corrida. Documentar el modo de transferencias, respuesta esperada y ausencia de efectos. |

**[?]**
Conservar el desglose de las demás cabeceras y observaciones de menor severidad desde los informes completos. Comparar reglas y cobertura antes y después de los cambios. Una alerta omitida por configuración no acredita corrección.

## 5. Cierre mínimo de OE4

**[SPEC]**
1. Fijar la revisión candidata y el perfil. Confirmar la publicación de los informes de Dependency-Check con datos de la entrega.
2. Para RNF-44, adjuntar evidencia de secretos, inventario de endpoints y revisión de gateway y contenedores sin hallazgos altos pendientes. Para RNF-45, relacionar cada incremento con análisis estático y de dependencias y documentar cualquier laguna histórica. Comprobar que no queden altos o críticos abiertos.
3. Adjuntar las pruebas de acceso y la reevaluación comparable de ZAP con reglas y excepciones. Tratar cada riesgo residual sin reducir los umbrales. Repetir los controles de E4 afectados por cambios.
4. Acordar el alcance ASVS y actualizar tablas 26 y 30, figuras C.28 y C.29 y anexo de trazabilidad con evidencias saneadas.

## 6. Historial

**[NOTE]**
- 1.1.0 · Repetición local y correcciones del archivo de informes y de T-17.
- 1.0.0 · Contraste inicial de E3 con los registros de ejecución y el catálogo ASVS.
