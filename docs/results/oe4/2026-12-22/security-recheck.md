# E3 · Repetición local de las correcciones
**Version 1.0.0** · InterWallets · 22/12/2026

## 1. Alcance

**[SPEC]**
Rama codex/oe4-verification sobre 3262d23, con cambios locales y adaptación del [PR #58](https://github.com/tfe-interwallets/interwallets/pull/58) en 6886ea5. Esta serie complementa el [dictamen histórico](security-evidence.md). Se mantuvo el umbral CVSS ≥ 7. No se publicaron cambios en GitHub.

## 2. Archivo de Dependency-Check

**[BUG]**
La versión 13.1.0 del complemento usa el directorio de informes de Gradle con la subcarpeta dependency-check. La ruta anterior buscaba los archivos directamente en build/reports. Se reprodujo la falta de coincidencias al aplicar el patrón anterior sobre la muestra.

**[SPEC]**
[Gradle](../../../../build.gradle.kts) fija ahora la ruta y el [flujo](../../../../.github/workflows/dependency-check-back.yml) exige los tres archivos con contenido. El paso de publicación se intenta también ante errores para conservar resultados parciales. Un resultado incompleto impide aprobar el trabajo.

Se consultaron outputDir y formats de dependencyCheckAggregate con Gradle en modo local. Se utilizó ReportGenerator del complemento con una lista vacía de dependencias en un directorio de prueba aislado. Se comprobaron los nombres y se leyeron JSON y SARIF. El bloque Bash extraído del flujo produjo los siguientes códigos.

| Muestra | Código esperado | Observado |
|---|---:|---:|
| HTML, JSON y SARIF con contenido | 0 | 0 |
| Ningún informe | 1 | 1 |
| Solo HTML vacío | 1 | 1 |
| Solo JSON vacío | 1 | 1 |
| Solo SARIF vacío | 1 | 1 |

**[NOTE]**
La prueba acredita el mecanismo de generación y control. El entorno local no tenía base NVD en la ruta configurada ni NVD_API_KEY en el proceso. No se obtuvo un resultado nuevo sobre dependencias reales ni se comprobó la descarga del artefacto desde GitHub.

## 3. Cambios de #58

**[SPEC]**
- **40042.** Con un JWT válido, la [prueba del gateway](../../../../apps/backend/api-gateway/src/test/java/com/interwallets/gateway/GatewaySecurityTests.java) falló inicialmente por la presencia de components. Con show-details en never pasó la misma prueba. El cuerpo contiene status y omite components, details y discoveryClient. Se aplicó el ajuste al gateway y a los cinco servicios. La comprobación HTTP específica se hizo en el gateway.
- **10037.** Se desactivó poweredByHeader en [Next.js](../../../../apps/web/next.config.ts). La [prueba de configuración](../../../../apps/web/next.config.test.ts) pasó y GET /login en el servidor local de desarrollo devolvió 200 sin X-Powered-By.
- **10202.** El formulario invoca la [acción de inicio de sesión](../../../../apps/web/lib/access/sign-in.ts). La prueba unitaria comprueba la delegación a Keycloak. Falta demostrar la validación de origen para las instancias señaladas. Se conservó WARN en lugar de la exclusión general propuesta.
- **10038.** CSP sigue pendiente de corrección o decisión documentada sobre el riesgo residual. Se mantuvo WARN.

**[NOTE]**
Se verificaron los valores de las [reglas](../../../../.zap/rules.tsv). 40042 y 10037 quedan en FAIL. No se repitió el análisis dinámico de ZAP. Los recuentos históricos se mantienen sin reclasificación.

## 4. Regresión y cierre

**[SPEC]**
Pasaron 328 pruebas de backend y 174 de web, sin fallos ni omisiones. El [desglose de esta serie](security-recheck-tests.csv) procede de los XML de Gradle y el resumen de Vitest de 23 archivos. Se forzó la repetición de las tareas test de los seis módulos con Java 25, Gradle Wrapper sin conexión y sin paralelismo. Gradle terminó correctamente en 7 min 20 s. Se ejecutó pnpm test:web con pnpm 10.33.3.

**[NOTE]**
Durante el apagado se registraron un rechazo de tareas del ejecutor de Netty y pérdida de conexión JDBC en una tarea programada de Transferencias. Los XML no registran errores de prueba. No se atribuye una causa definitiva a estos mensajes.

**[?]**
E3 sigue abierta. En la revisión de entrega faltan los informes reales de dependencias, la publicación comprobada, los resultados de análisis estático y secretos, el inventario y revisión de configuración de RNF-44, y la comparación de los seis informes de ZAP. Para RNF-45 se mantiene el criterio de ausencia de hallazgos altos o críticos abiertos por incremento. Confirmar el alcance ASVS y conservar la evidencia de acceso en la misma revisión.

## 5. Historial

**[NOTE]**
- 1.0.0 · Correcciones de integración y repetición de pruebas locales.
