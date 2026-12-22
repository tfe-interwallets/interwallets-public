# T-05 · Verificación después de corregir Movimientos y trazas
**Version 1.0.0** · InterWallets · 22/12/2026

## AI READING INSTRUCTION

Leé [SPEC] para los resultados y [NOTE] para los límites de la muestra.

## 1. Cambios y criterio de cierre

**[SPEC]**
Se repitió el ensayo de [T-05](data-exposure.md) en codex/oe4-verification, sobre 3262d23 con cambios locales. Se conservan la [medición inicial](privacy-results.json) y la [nueva serie](privacy-recheck.json) por separado.

- **RNF-41.** [Consultas](../../../../apps/backend/query-service/src/main/java/com/interwallets/query/application/MovementIds.java) genera el identificador público con HMAC-SHA-256 y codificación Base64URL sin relleno. La entrada delimita proveedor, vínculo e identificador del movimiento. El cambio se aplica también a los datos existentes, sin modificar los saldos iniciales ni sus referencias internas.
- **RNF-42.** El [filtro compartido](../../../../apps/backend/common-tracing/src/main/java/com/interwallets/common/tracing/TracePrivacyAutoConfiguration.java) elimina los atributos de URL concreta http.url, http.target, url.full, url.path y url.query en observaciones de cliente y servidor. Se conservan las plantillas de ruta y el estado. Se mantuvo la exportación OTLP por HTTPS con muestreo del 100 % en el laboratorio.

## 2. Comparación

**[SPEC]**
Los recuentos representan muestras con al menos una coincidencia sobre las examinadas. Los segmentos incluyen llamadas entre servicios. No deben interpretarse como usuarios ni cuentas diferentes.

| Canal | Antes | Después |
|---|---:|---:|
| Respuestas del BFF | 7 de 64 | 0 de 65 |
| Movimientos dentro de esas respuestas | 7 de 7 | 0 de 8 |
| Segmentos de traza | 680 de 4.036 | 0 de 4103 |
| Líneas de registros | 0 de 4.153 | 0 de 4033 |

Las 57 respuestas correctas y ocho de error fueron legibles. Se verificaron seis referencias enmascaradas. Se añadió una consulta repetida que comprobó diez identificadores únicos, opacos y estables en el mismo orden y movimientos presentes en ambos vínculos de saldo inicial. La [prueba del servicio](../../../../apps/backend/query-service/src/test/java/com/interwallets/query/application/MovementIdsTests.java) comprueba además la separación por proveedor, vínculo, movimiento y clave.

| Emisor OTLP | Segmentos afectados antes | Segmentos afectados después | Recibidos después |
|---|---:|---:|---:|
| api-gateway | 0 | 0 | 594 |
| consent-service | 0 | 0 | 983 |
| query-service | 151 | 0 | 381 |
| integration-service | 352 | 0 | 1456 |
| transfer-service | 0 | 0 | 410 |
| audit-service | 0 | 0 | 96 |
| sim-a | 93 | 0 | 96 |
| sim-b | 83 | 0 | 86 |
| sim-c | 1 | 0 | 1 |

Los 410 lotes recibidos de nueve emisores y las líneas de 17 contenedores no presentaron coincidencias con los marcadores de cuenta, token o secreto de la prueba. Se siguen contando por separado una línea con nombre de usuario sintético en Keycloak y 13 apariciones del parámetro predeterminado del almacén de certificados públicos.

## 3. Regresión y reproducción

**[SPEC]**
Se repitieron las [376 pruebas Java de once módulos](privacy-recheck-tests.csv) sin fallos, errores ni omisiones. Pasaron ocho pruebas web de Movimientos, el formato de los dos archivos web, la validación de configuración de despliegue y los tres modelos de Compose. La regresión integrada incluyó las seis órdenes con débito y crédito, 18 eventos de operación, cuatro de consentimiento, T-01 y T-19.

Con los [requisitos del entorno de pruebas](../../../implementation/internal-tls.md), desde la raíz, ejecutar las comprobaciones siguientes con datos sintéticos.

```powershell
node scripts/transfer/privacy-check.js test
pnpm test:web apps/web/lib/movements
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PrivacyEvidence
./gradlew.bat :backend:common-tracing:test --rerun :backend:query-service:test --rerun :backend:integration-service:test --rerun :backend:simulators:sim-a:test --rerun :backend:simulators:sim-b:test --rerun :backend:simulators:sim-c:test --rerun :backend:api-gateway:test --rerun :backend:common-security:test --rerun :backend:audit-service:test --rerun :backend:consent-service:test --rerun :backend:transfer-service:test --rerun --max-workers=2 --parallel --continue --console=plain
```

**[NOTE]**
La primera repetición se interrumpió al recibir 502 en la lectura inicial de vinculación. No se determinó la causa. La serie de resultados corresponde exclusivamente al nuevo laboratorio que completó el recorrido. Se mantuvieron los criterios anteriores y se añadió la comprobación de estabilidad.

## 4. Entrega y límites

**[NOTE]**
En instalaciones existentes, configurar una [clave independiente y estable](../../../implementation/reference-protection.md) para Consultas antes de arrancar la versión nueva. Los IDs públicos anteriores cambian una vez. La aplicación web consume el campo como cadena. No se efectuó despliegue ni se modificaron entornos remotos.

Los resultados cubren las muestras y los marcadores de [la verificación original](data-exposure.md). La exportación incluye nueve emisores y una lectura directa del saldo de Sim-C. El receptor se inicia tras el arranque de los servicios. No se acredita la captura de todos los segmentos de arranque ni la ausencia universal de datos sensibles. Mantener el control de acceso y minimización de registros operativos independiente de la auditoría protegida.

## 5. Historial de cambios

**[NOTE]**
- 1.0.0 · Serie posterior a las correcciones de los dos hallazgos de T-05.
