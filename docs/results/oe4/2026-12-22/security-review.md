# OE4 · Reevaluación de seguridad del prototipo
**Version 1.7.0** · InterWallets · 22/12/2026

## AI READING INSTRUCTION

Leé [SPEC] para el criterio y los resultados, [NOTE] para el alcance y [?] para las decisiones pendientes.

## 1. Dictamen

**[SPEC]**
OE4 sigue **parcial**. [T-19](session-validation.md) quedó verificada en el perfil integrado local. [T-01](temporary-lockout.md) quedó verificada en el mismo perfil. [T-05](privacy-recheck.md) superó la verificación de las dos correcciones en el laboratorio. [T-12](kafka-authorization.md) confirmó las denegaciones, su registro y conservación. E4 queda verificada para el prototipo local. Falta E3 para el cierre global. E3 y E4 son los apartados del análisis de entrega. Los escenarios homónimos de resiliencia corresponden a OE6.

Se contrastó el Documento Final 19.0, §§ 3.2, 3.3.7, 4.1.9 y 4.3.2, tablas 26 y 30, con los [ensayos del 21](../2026-12-21/README.md) y la [regresión del 22](README.md). GitHub mantenía [main en 3262d23](https://github.com/tfe-interwallets/interwallets/commit/3262d23). La rama local codex/oe4-verification contiene cambios sin confirmar, incluida la adaptación de #50 y las protecciones RNF-04 y RNF-38. El ensayo integrado del 22 excluye #58.

**[NOTE]**
Se cotejaron los XML de cinco módulos con [el resumen](transport-tests.csv). Coinciden 229 pruebas, sin fallos, errores ni omisiones. Son la misma serie. No incluyen Query ni la web. La tabla 30 contabiliza 12 amenazas cubiertas, cinco parciales y dos sin prueba. Se conserva como referencia histórica hasta contar con evidencia comparable de una versión identificada.

## 2. E4 · Decisiones y pruebas prioritarias

**[SPEC]**

| Amenaza | Evidencia verificada | Qué falta para cerrar |
|---|---|---|
| T-19 · RNF-37 | El gateway valida el JWT y contrasta sesión, sujeto y roles con Keycloak en cada petición. Ambas pruebas con token vigente devolvieron 401 inmediatamente tras cierre o retirada de rol. El control independiente mantuvo 200. | Incorporar la [evidencia](session-validation.md) a la tabla 30 y validar el mapeo de roles en el entorno de entrega. |
| T-12 · RNF-46 | [Verificación de Kafka](kafka-authorization.md). Nueve publicaciones denegadas y registradas, siete particiones sin cambios y tres entregas autorizadas. Nueve registros recuperados al reemplazar el broker. | Incorporar a la tabla 30 y comprobar la configuración del broker privado en la entrega. |
| T-01 · RNF-36 y RNF-39 | [Bloqueo temporal](temporary-lockout.md) en el quinto fallo, rechazo durante 60 s configurados y recuperación automática con contador a cero. Ocho eventos correlacionados. | Incorporar a la tabla 30 y comprobar la configuración efectiva de la entrega. |
| T-05 · RNF-05, 41 y 42 | Tras corregir [dos exposiciones](data-exposure.md), la [nueva serie](privacy-recheck.md) encontró cero referencias completas en 65 respuestas, 4.103 segmentos y 4.033 líneas de registros. | Configurar la clave de Consultas en destino, incorporar los resultados a la tabla 30 y revisar la minimización de identidades en los registros de acceso. |

**[?]**
El criterio de T-19 en la tabla 26 exige rechazo en la solicitud siguiente. RNF-37 repite «manipulados» en su criterio. Corregir la errata e incluir revocación.

## 3. Resto de la tabla 30

**[NOTE]**
«Previa» identifica pruebas citadas por el Word que deben enlazarse a la entrega. «Local» identifica resultados de los ensayos del 21 y 22. T-16 y T-17 se detallan en E3.

| Amenaza | Base de evaluación | Evidencia que conservar o completar |
|---|---|---|
| T-02 | Previa y local · validación JWT | Rechazo por firma, emisor, audiencia y caducidad en common-security y gateway. |
| T-03 | Previa y [local](access-tests.csv) · acceso entre usuarios | QueryCrossUserTests, ConsentProviderApiTests y TransferControllerTests juntos en la versión final. |
| T-04 | Previa y local · separación de permisos | 403 de solo lectura, operación permitida con autorización y ausencia de efecto tras rechazo. |
| T-06 | Local · seis órdenes y 18 eventos | Unir orden, titular, instante y resultado por correlación con evidencia de T-10. La cadena de hashes puede diferirse si se acredita integridad y se corrige la descripción. |
| T-07 | Local · RNF-38 y RNF-04 | Siete referencias protegidas y seis intenciones consumidas sin huellas, permisos y [TLS](README.md). Adjuntar control de secretos de la versión final. El laboratorio usa proveedores simulados. |
| T-08 | Previa y local · autenticación reforzada | Pruebas de factor reciente para vinculación y orden, con rechazo sin autorización vigente. |
| T-09 | Previa · idempotencia | Resultado de repetición concurrente y una única orden con efecto. |
| T-10 | Local · permisos y conservación | Denegación de cambios y borrado, lectura autorizada y recuperación tras reinicio. Formalizar responsables y plazo. Se configuraron 30 días y se ensayó la expiración en 15 s por separado. |
| T-11 | Previa · validación de adaptadores | Casos inválidos y ausencia de alteración. Separar las pruebas de respuesta incompleta de OE6. |
| T-13 | Previa · GatewayRateLimitTests | Conservar 429 y continuidad de las solicitudes admisibles. Una ráfaga no acredita capacidad general bajo carga. |
| T-14 | Previa · límites por usuario | Añadir desglose por operación e inventario actualizado de rutas. |
| T-15 | Previa · rutas internas | Reunir GatewaySecurityTests, DisabledTransferDemoTests y OpenApiDocs con el perfil de entrega. |
| T-16 | Histórica · análisis estático y dependencias | Adjuntar informes y estado de hallazgos de cada incremento según RNF-45. |
| T-17 | [Correcciones locales](security-recheck.md) | Confirmar la configuración efectiva y los informes de E3 en la revisión candidata. |
| T-18 | Previa y local · consentimiento | Conservar denegación tras revocación y caducidad en consulta, junto con auditoría, reversión y renovación. Es independiente de T-19. |

## 4. E3 · Evidencia del ciclo de desarrollo seguro

**[SPEC]**
GitHub informó éxito en CI, SonarQube, dependencias web y backend y secretos en los tres extremos de PR consultados. Los enlaces identifican las corridas por incremento. Ninguna de estas series corresponde al conjunto de cambios locales.

| PR y revisión | SonarQube | Backend | Web | Secretos |
|---|---|---|---|---|
| [#50](https://github.com/tfe-interwallets/interwallets/pull/50) · 2c3eee6 · abierto | [49930633818](https://github.com/tfe-interwallets/interwallets/actions/runs/49930633818) | [49930633741](https://github.com/tfe-interwallets/interwallets/actions/runs/49930633741) | [49930633868](https://github.com/tfe-interwallets/interwallets/actions/runs/49930633868) | [49930633782](https://github.com/tfe-interwallets/interwallets/actions/runs/49930633782) |
| [#58](https://github.com/tfe-interwallets/interwallets/pull/58) · 6886ea5 · abierto | [50332731777](https://github.com/tfe-interwallets/interwallets/actions/runs/50332731777) | [50332731926](https://github.com/tfe-interwallets/interwallets/actions/runs/50332731926) | [50332731725](https://github.com/tfe-interwallets/interwallets/actions/runs/50332731725) | [50332731734](https://github.com/tfe-interwallets/interwallets/actions/runs/50332731734) |
| [#61](https://github.com/tfe-interwallets/interwallets/pull/61) · a1574f7 · integrado | [50729776182](https://github.com/tfe-interwallets/interwallets/actions/runs/50729776182) | [50729776106](https://github.com/tfe-interwallets/interwallets/actions/runs/50729776106) | [50729776475](https://github.com/tfe-interwallets/interwallets/actions/runs/50729776475) | [50729776474](https://github.com/tfe-interwallets/interwallets/actions/runs/50729776474) |

Consultar el [dictamen E3](security-evidence.md) y los [12 registros de CI](ci-evidence.csv). Dependency-Check declaró cero vulnerabilidades en los tres PR. En los tres faltó el archivo en la ruta de publicación. Queda pendiente acreditar RNF-44 y RNF-45 para la entrega.

### 4.1 Registro de análisis dinámico

**[NOTE]**
La [corrida 49960424525](https://github.com/tfe-interwallets/interwallets/actions/runs/49960424525) en 1c3afd7 confirma 0 altas, 5 medias, 11 bajas y 16 informativas en el resumen de seis informes. Se contrastaron las alertas con el registro del trabajo y la [propuesta #58](https://github.com/tfe-interwallets/interwallets/blob/6886ea5/docs/security-dast.md). No se inspeccionaron los HTML originales.

| Alerta histórica | Estado de la propuesta | Evidencia pendiente |
|---|---|---|
| 40042 · media · audit | #58 restringe detalles de salud | Contrastar ubicación del informe y resultado posterior para audit. |
| 40042 · media · integration | Mismo cambio | Conservar resultado de integration. |
| 40042 · media · query | Mismo cambio | Conservar resultado de query. |
| 10038 · media · CSP | WARN en #58 | Acreditar corrección o justificar impacto, mitigación y aceptación residual. |
| 10202 · media · formulario | IGNORE en #58 | Adjuntar prueba del control equivalente para el formulario concreto y validar la clasificación. La exclusión por sí sola no demuestra un falso positivo. |

Las tres apariciones de 40042 corresponden a /actuator/health del gateway. El catálogo de transferencias devolvió 503 en esa corrida. Ver el [desglose y la reevaluación pendiente](security-evidence.md).

### 4.2 Selección ASVS y cierre

**[?]**
Ratificar el alcance de la [matriz ASVS 5.0.0](asvs-matrix.csv). El Word propone nivel 2 general y 3 para transferencias. Las 24 filas propuestas amplían el [contraste parcial de V16](../2026-12-21/README.md) resumido a continuación.

| Selección previa | Actualización local | Falta |
|---|---|---|
| 16.1.1 | Inventario parcial de registros y plazos | Responsables, destinos y plazo acordado. |
| 16.2.1 | Órdenes, consentimientos y accesos auditados | Muestra correlacionada por acción y resultado. |
| 16.2.5 | Se retiraron las URL concretas. [Prueba de T-05](privacy-recheck.md) sin referencias completas en las muestras. | Verificar los destinos de la entrega y la minimización del nombre de usuario en Keycloak. |
| 16.3.1 y 16.3.2 | LOGIN, LOGIN_ERROR, LOGOUT, 401 y 403 | Vincular la evidencia de entrega con el [registro del bloqueo](temporary-lockout.md). |
| 16.4.2 | Permisos, rechazo de cambios y archivo recuperado | Comprobar roles en destino y declarar límites administrativos. |
| 16.5.2 | Recuperación del catálogo en ensayo acotado | Conciliar el error histórico y acreditar mensaje y ausencia de efectos. |

**[SPEC]**
E4 cuenta con evidencia local de los cuatro controles. Para E3, reunir en una misma revisión las correcciones elegidas de #50 y #58, el perfil protegido y los controles de E3. Archivar evidencia saneada accesible al tribunal. Declarar el resultado para el prototipo probado. La operación pública, la alta disponibilidad del archivo, la rotación automática de certificados y la custodia de tokens de proveedores reales quedan fuera de lo demostrado.

## 5. Historial de cambios

**[NOTE]**
- 1.7.0 · Verificación local de T-17 y archivo de informes.
- 1.6.0 · Revisión de E3 y enlaces a matriz e informes.
- 1.5.0 · Verificación de T-12 y cierre local de E4.
- 1.4.0 · Correcciones y regresión integrada de T-05.
- 1.3.0 · Dos exposiciones detectadas en T-05.
- 1.2.0 · Registro y comprobación integrada de T-01.
- 1.1.0 · Verificación integrada de T-19 y actualización de E4.
- 1.0.0 · Reevaluación de las 19 amenazas y separación de evidencia local, histórica y pendiente.
