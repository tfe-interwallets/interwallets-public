# T-05 · Datos sensibles en respuestas, registros y trazas
**Version 1.0.0** · InterWallets · 22/12/2026

## AI READING INSTRUCTION

Leé [SPEC] para la evidencia, [BUG] para las exposiciones reproducidas y [NOTE] para el alcance.

## 1. Dictamen

**[NOTE]**
Este informe conserva la medición inicial. Ver la [serie posterior a las correcciones](privacy-recheck.md) para el estado actualizado.

**[SPEC]**
T-05 sigue abierta. La regla de la tabla 26 del Documento Final 19.0 exige que el identificador de cuenta completo quede fuera de las respuestas y registros. El perfil integrado local en codex/oe4-verification, sobre la base 3262d23 con cambios locales, incumple ese criterio. La prueba negativa devuelve un estado de error cuando detecta una exposición o una muestra incompleta.

| Respuestas del BFF | Muestras | Con referencias A/B |
|---|---:|---:|
| Transferencias correctas | 26 | 0 |
| Proveedores | 4 | 0 |
| Saldos | 19 | 0 |
| Movimientos | 7 | 7 |
| Errores de transferencias | 8 | 0 |
| Total | 64 | 7 |

Se inspeccionaron cabeceras y cuerpos en memoria. Se pudieron leer todas las respuestas observadas. El catálogo presentó las seis referencias con cuatro asteriscos y cuatro dígitos. Los resultados corresponden a la segunda ejecución. La primera se detuvo después de detectar seis respuestas con coincidencias entre 55 correctas y ocho de error. No se suman ambas series.

### 1.1 Movimientos · RNF-41

**[BUG]**
Los catorce valores detectados en las siete respuestas corresponden al campo id de los movimientos. Son apariciones repetidas de referencias de dos cuentas en los saldos iniciales. Las migraciones de [Sim-A](../../../../apps/backend/simulators/sim-a/src/main/resources/db/migration/V4__transfer_accounts.sql) y [Sim-B](../../../../apps/backend/simulators/sim-b/src/main/resources/db/migration/V4__transfer_accounts.sql), y los reinicios de [A](../../../../apps/backend/simulators/sim-a/src/main/resources/db/sim-reset.sql) y [B](../../../../apps/backend/simulators/sim-b/src/main/resources/db/sim-reset.sql), forman esos identificadores concatenando OPEN- y la referencia externa. [RemoteQueryReader](../../../../apps/backend/query-service/src/main/java/com/interwallets/query/application/RemoteQueryReader.java) añade el código del proveedor y devuelve el identificador externo. El campo accountId ya usa el vínculo local.

Priorizar un identificador público opaco, estable por proveedor, vínculo y movimiento. Verificar unicidad, estabilidad entre consultas y compatibilidad con la interfaz. El control debe cubrir datos ya persistidos y proveedores que devuelvan referencias compuestas. Cambiar solo las semillas dejaría ese caso sin protección.

### 1.2 Trazas · RNF-42

**[BUG]**
El receptor de laboratorio recibió 387 lotes OTLP con 4.036 segmentos de traza. En 680 segmentos se detectaron referencias completas en el atributo http.url. Son segmentos de operaciones y llamadas internas, no 680 cuentas ni 680 usuarios.

| Servicio | Segmentos recibidos | Con referencia en http.url |
|---|---:|---:|
| api-gateway | 588 | 0 |
| consent-service | 983 | 0 |
| query-service | 367 | 151 |
| integration-service | 1408 | 352 |
| transfer-service | 415 | 0 |
| audit-service | 98 | 0 |
| sim-a | 93 | 93 |
| sim-b | 83 | 83 |
| sim-c | 1 | 1 |
| Total | 4.036 | 680 |

[Consultas](../../../../apps/backend/query-service/src/main/java/com/interwallets/query/infrastructure/client/IntegrationServiceClient.java) incluye la referencia en las rutas de Integración. Los adaptadores también la usan en las llamadas a los simuladores. Se observó el atributo en ambos extremos. Sim-C recibió una consulta de saldo directa de laboratorio, separada de las operaciones A/B.

Antes de habilitar la exportación, conservar las plantillas de ruta y excluir los valores concretos de las URL en los segmentos de cliente y servidor. Validar la corrección sobre los lotes efectivamente exportados. El [perfil de despliegue](../../../../deploy/compose.yml) declara la exportación desactivada. El resultado aporta evidencia de laboratorio y no demuestra exposición en producción.

## 2. Registros y límites de la muestra

**[SPEC]**
Se examinaron 4.153 líneas no vacías de 17 contenedores. El [desglose agregado](privacy-results.json) incluye respuestas, líneas por componente y lotes por servicio. No se detectaron referencias de cuenta de la muestra en los registros. Tampoco se observaron coincidencias con los patrones de JWT, Bearer, credenciales y claves privadas buscados en los tres canales.

- En Keycloak se detectó una línea con un nombre de usuario sintético. Revisar si se necesita en la salida operativa, restringir su lectura y mantener la atribución necesaria en la auditoría protegida.
- Se contaron por separado 13 apariciones del parámetro predeterminado del almacén de confianza. El [emisor de certificados del laboratorio](../../../../deploy/scripts/issue-tls.sh) importa allí el certificado público de la CA. Evitar imprimir parámetros de contraseña en el arranque.
- Se verificaron también los resultados anteriores del recorrido integrado de seis órdenes, cuatro eventos de consentimiento y recuperación de dos rechazos del gateway. Pasaron T-01 y T-19. La salida global fue 1 por los hallazgos de T-05.

**[NOTE]**
Se buscaron marcadores de cuentas sintéticas A/B, la ruta de saldo de C y campos de referencia externa. Se contrastaron también valores efímeros disponibles en el entorno de cada proceso verificador. El receptor de trazas solo conoce los de su contenedor. El análisis de respuestas cubre los cuerpos y cabeceras disponibles en Playwright bajo /api/bff/ durante el recorrido. Se excluyen los intercambios internos de autenticación y las cabeceras que el navegador omita. No se inspeccionaron todas las rutas, registros persistentes ni formatos posibles de secreto. La comprobación de trazas cubre los lotes recibidos durante el ensayo, con muestreo configurado al 100 %. El receptor arranca después de levantar los servicios y no acredita cobertura del arranque.

## 3. Reproducción y cierre

**[SPEC]**
Desde la raíz, con los [requisitos del laboratorio](../../../implementation/internal-tls.md), ejecutar las pruebas del [detector](../../../../scripts/transfer/privacy-check.js) y el [recorrido integrado](../../../../scripts/transfer/verify.ps1).

```powershell
node scripts/transfer/privacy-check.js test
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PrivacyEvidence
```

El perfil temporal habilita OTLP sobre HTTPS dentro del proyecto Docker desechable. El receptor cuenta coincidencias en memoria. Las salidas de T-05 solo muestran categorías y recuentos. No publicar la salida completa de Docker ni capturas sin sanear.

Para cerrar, repetir la serie tras las correcciones. Exigir las seis máscaras, respuestas de éxito y error legibles, muestras de los 17 componentes y de los nueve emisores de trazas, y cero referencias completas o credenciales en los tres canales. Revisar por separado el tratamiento de datos identificativos de acceso.

## 4. Historial de cambios

**[NOTE]**
- 1.0.0 · Verificación ampliada de T-05 para la tabla 30 y E4.
