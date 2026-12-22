# Escaneo de dependencias (SCA)
**Version 1.4.0** · InterWallets · 2026-12-22

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Qué herramienta escanea qué

**[SPEC]**
El proyecto usa **una herramienta por ecosistema**. OSV-Scanner escanea el front y OWASP Dependency-Check escanea el backend. Ninguna de las dos cubre la parte de la otra.

| Parte | Ecosistema | Herramienta | Workflow | Qué lee |
| --- | --- | --- | --- | --- |
| **Front** (`apps/web`) | JavaScript, pnpm | **OSV-Scanner** | `.github/workflows/dependency-scan-web.yml` | `pnpm-lock.yaml` |
| **Backend** (`apps/backend`) | Java, Gradle | **OWASP Dependency-Check** (plugin de Gradle) | `.github/workflows/dependency-check-back.yml` | Las dependencias que resuelve Gradle en cada subproyecto (`dependencyCheckAggregate`) |

Los dos workflows corren en cada pull request, en los push a `main`, `master` y `develop`, una vez por semana (lunes 04:41 UTC) y a mano (`workflow_dispatch`). También aceptan `workflow_call`, así que `deploy.yml` los puede usar como compuerta.

## 2. Por qué dos herramientas

**[NOTE]**
La idea original era usar OWASP Dependency-Check para el backend y para el front. Sin embargo, su soporte para pnpm todavía es experimental. Por eso decidimos combinar dos herramientas, cada una en el ecosistema donde es más sólida, para que la cobertura sea mayor.

- **OSV-Scanner para el front.** Lee `pnpm-lock.yaml` de forma nativa y consulta OSV.dev, que incluye las alertas de GitHub para npm. Dependency-Check también puede escanear pnpm, pero solo con un analizador experimental que llama a `pnpm audit` por debajo.
- **Dependency-Check para el backend.** El plugin de Gradle resuelve las dependencias por su cuenta, incluidas las transitivas y las que fijan los BOM de Spring Boot y Spring Cloud, así que **no necesita lockfile**. OSV-Scanner, en cambio, solo puede escanear Gradle si hay `gradle.lockfile`, y el proyecto no los tiene.
- **No se duplican hallazgos.** En `build.gradle.kts`, los analizadores de JavaScript de Dependency-Check (`nodeAudit`, `nodePackage`, `retirejs`) están apagados. El job de OSV escanea solo `pnpm-lock.yaml`.
- **SonarQube no reemplaza a ninguna.** `sonarqube.yml` hace SAST, o sea que analiza el código propio. El SCA, en cambio, busca vulnerabilidades conocidas (CVE) en las librerías de terceros.

## 3. Criterio de falla

**[SPEC]**

| Herramienta | Cuándo falla el job |
| --- | --- |
| OSV-Scanner (front) | Cuando hay **cualquier** vulnerabilidad conocida en `pnpm-lock.yaml`, sin filtrar por severidad |
| Dependency-Check (backend) | Cuando una dependencia tiene un CVE con **CVSS ≥ 7** (alto o crítico), según `failBuildOnCVSS = 7.0f` |

El flujo exige un HTML, un JSON y un SARIF de Dependency-Check con contenido. Si falta alguno, falla el trabajo. El paso de publicación intenta conservar los disponibles en el artefacto `dependency-check-report` incluso si falla el análisis. OSV-Scanner deja el resultado en el registro del trabajo.

## 4. Excepciones

**[SPEC]**
Cada excepción lleva el CVE, el motivo y una fecha de revisión. Se registra también en el registro de hallazgos.

- **Backend:** `config/dependency-check/suppressions.xml`, con una entrada `<suppress until="AAAA-MM-DDZ">` por CVE. El archivo tiene un ejemplo comentado.
- **Front:** `osv-scanner.toml` en la raíz, con una entrada `[[IgnoredVulns]]` por vulnerabilidad (`id`, `reason`, `ignoreUntil`). Ese archivo todavía no existe: se crea con la primera excepción.

Ninguna excepción se resuelve bajando el umbral.

### Overrides de dependencias transitivas

**[SPEC]**
Cuando el paquete que trae una dependencia vulnerable no la actualiza, se fuerza la versión corregida con `pnpm.overrides` en el `package.json` raíz. Cada override usa un selector por rango para no forzar un major distinto.

| Override | Motivo | Cuándo se quita |
| --- | --- | --- |
| `cross-spawn@<7.1.1` → `^7.1.2` | GHSA-w3gc-668g-rf8f. Lo trae `eslint@10` (vía `@nx/eslint`) con el rango `^7.0.6` | Cuando el lockfile resuelva `cross-spawn` ≥ 7.1.1 sin el override |
| `minimatch@>=11.0.0 <11.0.10` → `^11.0.13` | GHSA-3924-r96c-gp9w. `@nx/devkit@24.1.x` fija `minimatch@11.0.8` y `@eslint/config-array` resolvía 11.0.9 | Cuando `@nx/devkit` deje de fijar una versión vulnerable |
| `semver@>=7.0.0 <7.8.6` → `^7.8.6` | GHSA-rfgr-cjwv-66j6. `nx@24.1.0` fija `semver@7.8.5` | Cuando `nx` deje de fijar una versión vulnerable |

En el backend se usa `constraints` en el bloque `subprojects` de `build.gradle.kts`. Un constraint solo sube la versión, nunca la baja.

| Constraint | Motivo | Cuándo se quita |
| --- | --- | --- |
| `org.apache.httpcomponents:httpclient` → `4.5.14` | CVE-2020-13956. `eureka-client` 2.0.x declara 4.5.3 y Spring Boot 4 ya no gestiona httpclient 4 | Cuando `eureka-client` declare ≥ 4.5.13 |
| `commons-jxpath:commons-jxpath` → `1.4.0` | CVE-2022-40159 y CVE-2022-40160 (disputados por los mantenedores). Lo trae `netflix-infix` (vía `eureka-client`) en 1.3 | Cuando Eureka deje de depender de `netflix-infix` o declare ≥ 1.4.0 |

### Registro de hallazgos (backend)

**[SPEC]**

| Fecha | Dependencia | CVE | Resolución |
| --- | --- | --- | --- |
| 2026-12-15 | `httpclient5` 5.5.2 | CVE-2026-71290, CVE-2026-64607 | Subida a Spring Boot 4.2.0 → 5.6.5 |
| 2026-12-15 | `httpcore5` y `httpcore5-h2` 5.3.6 | CVE-2026-54399, CVE-2026-54428 | Subida a Spring Boot 4.2.0 → 5.4.4 |
| 2026-12-15 | `kafka-clients` 4.1.2 | CVE-2026-41115 | Subida a Spring Boot 4.2.0 → 4.4.0 (fuera del rango 4.0.0–4.3.0) |
| 2026-12-15 | `kotlin-stdlib` 2.2.21 | CVE-2026-53914 | Subida a Spring Boot 4.2.0 → 2.4.21. El CVE afecta al plugin de Gradle de Kotlin, no a la stdlib |
| 2026-12-15 | `opentelemetry-*` 1.55.0 | CVE-2026-54285 | Subida a 1.68.0 y **excepción** hasta 2027-03-15: el CVE es de opentelemetry-js y el CPE de la NVD no distingue el lenguaje |
| 2026-12-15 | `opentelemetry-proto` 1.8.0-alpha | CVE-2026-39882, -40894, -41178, -44967, -54285 | Desaparece con Spring Boot 4.2.0. Además eran CVE de los SDK de Go, .NET, C++ y JS |
| 2026-12-15 | `httpclient` 4.5.3 | CVE-2020-13956 | Constraint → 4.5.14 |
| 2026-12-15 | `commons-jxpath` 1.3 | CVE-2022-40159, CVE-2022-40160 | Constraint → 1.4.0 |

## 5. Configuración necesaria

**[SPEC]**
- Secret de repositorio `NVD_API_KEY`. Se pide en `https://nvd.nist.gov/developers/request-an-api-key`. Sin la clave el job corre igual, pero la descarga de la NVD es muy lenta. No se versiona.
- El workflow del backend cachea la base de la NVD en `~/.gradle/dependency-check-data`, que es el directorio fijado en `dependencyCheck.data.directory`. Solo la primera corrida descarga la base completa.

## 6. Correr los escaneos en local

**[SPEC]**

**Backend:**

```bash
export NVD_API_KEY=<tu clave>   # opcional, pero sin clave la primera vez tarda mucho
./gradlew --no-parallel dependencyCheckAggregate
```

Los tres informes quedan en `build/reports/dependency-check/` con el nombre `dependency-check-report` y las extensiones `.html`, `.json` y `.sarif`. Comprobar el artefacto de la revisión entregada y conservar una copia saneada antes de que caduque.

**[BUG]** Con `org.gradle.parallel=true` (en `gradle.properties`), Gradle 9 corta `dependencyCheckAggregate` con el error `Resolution of the configuration ':backend:annotationProcessor' was attempted without an exclusive lock`. La tarea del proyecto raíz resuelve las configuraciones de todos los subproyectos, y Gradle no lo permite en modo paralelo. Solución: correr la tarea siempre con `--no-parallel`, como hace el workflow.

**Front:** con [OSV-Scanner](https://google.github.io/osv-scanner/) instalado:

```bash
osv-scanner --lockfile=pnpm-lock.yaml
```

## 7. Requisitos que cubre

**[NOTE]**

| Requisito | Qué pide | Cómo lo cubre |
| --- | --- | --- |
| **RNF-45** | Que cada incremento ejecute análisis estático y de dependencias, y que pase una compuerta de seguridad sin hallazgos altos o críticos abiertos | Cubre la parte de **dependencias**: los dos workflows corren en cada PR y fallan con hallazgos altos o críticos. Los reportes quedan como evidencia. El análisis estático lo cubre SonarQube |
| **T-16** (amenaza) | Mitigar dependencias vulnerables o componentes comprometidos | El SCA detecta CVE conocidos en las librerías del front y del back antes del merge |

## 8. Historial de cambios

**[NOTE]**
- 1.4.0 · Ruta explícita y comprobación de los tres formatos en CI.
- 1.3.1 · Override de pnpm para `semver` (GHSA-rfgr-cjwv-66j6).
- 1.3.0 · Subida a Spring Boot 4.2.0 y Spring Cloud 2026.0.0 (Boot 4.0 llega a fin de soporte el 2026-12-31). Constraints de Gradle para `httpclient` y `commons-jxpath`, excepción por CVE-2026-54285 y registro de hallazgos del backend.
- 1.2.0 · Overrides de pnpm para `cross-spawn` y `minimatch`. Subida a vitest 4 para eliminar `tinypool`, `glob` y `minimatch` vulnerables.
- 1.1.0 · Contexto de la decisión (Dependency-Check para ambos descartado por el soporte experimental de pnpm) y requisitos que cubre.
- 1.0.0 · OSV-Scanner para el front (pnpm) y OWASP Dependency-Check para el backend (Gradle), en workflows separados.
