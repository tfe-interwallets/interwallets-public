# DAST con OWASP ZAP
**Version 1.6.0** · InterWallets · 2026-12-24

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Estado y trazabilidad

**[SPEC]**
| Campo | Valor |
| --- | --- |
| Pendiente | M-01 de [entrega-final-pendientes](plans/entrega-final-pendientes.md) |
| Requisitos | RNF-45 · 3.3.7 · T-13, T-14, T-17 |
| Estado | [Ejecución histórica y hallazgos](results/oe4/2026-12-22/security-evidence.md). [Serie sobre la revisión integrada](results/oe4/2026-12-22-merged-ci/README.md), anterior a #65. Pendiente repetirla con las correcciones de #65. |
| Plan de origen | M-01 v1.0.0 (2026-12-13), unificado en este documento |

## 2. Contexto

**[NOTE]**
El pipeline tenía SAST (SonarQube), escaneo de secretos y tests, pero ninguna prueba dinámica contra el stack levantado. El DAST cubre ese hueco: ataca la aplicación en ejecución y deja informes HTML como evidencia para el TFE.

## 3. Qué cubre

**[SPEC]**
OWASP ZAP corre contra un stack efímero con dominios `*.localhost` y secretos descartables, nunca contra la VPS.

| Escaneo | Tipo | Objetivo | Autenticación |
| --- | --- | --- | --- |
| `zap-baseline` | Pasivo | `https://app.localhost`, a través de Caddy | Sin login |
| `zap-api-scan` | Activo | El OpenAPI de consent, query, transfer, integration y audit, enviado a `http://api-gateway:8080` | Token de `wallet.user` |

Todo el tráfico de la API pasa por el gateway, así que el escaneo también ejercita la validación de JWT, la audiencia, el rate limit y `denied-paths`.

**[NOTE]**
Límites de la primera versión:
- La web se escanea sin sesión. Las pantallas privadas quedan cubiertas a nivel API.
- La API se prueba con un solo usuario (`wallet.user`), así que el escaneo no detecta accesos de un usuario a datos de otro. Eso queda para las pruebas de acceso (M-06).
- El stack base deja las transferencias con `TRANSFER_MODE=off`. Hay que repetir el DAST con las transferencias activas.
- La opción `-I` permite advertencias. Las reglas configuradas como `FAIL` siguen siendo bloqueantes.

## 4. Diseño

**[SPEC]**
| Decisión | Alternativa descartada | Motivo |
| --- | --- | --- |
| OWASP ZAP | Burp Enterprise, Nuclei | ZAP es gratuito, tiene scripts para CI (baseline/api/full), lee OpenAPI y genera informes HTML que sirven como evidencia. Burp Enterprise es pago, y Nuclei solo cubre plantillas de CVEs conocidas. |
| ZAP como contenedor efímero (`docker run --rm`) en la red de Compose | ZAP como servicio en `deploy/compose.yml` | Si fuera un servicio terminaría desplegado en producción. Como contenedor efímero llega al gateway sin publicar puertos (el gateway sigue interno, como exige el Caddyfile) y no deja nada en el stack. |
| springdoc en los 5 servicios MVC | springdoc en el gateway | El gateway es Spring Cloud Gateway (WebFlux) y solo tiene `FallbackController` y `HealthSecuredController`: su spec saldría vacío. ZAP lee el spec de cada servicio y reescribe el servidor con `-O http://api-gateway:8080`. |
| `springdoc.api-docs.enabled=${SPRINGDOC_ENABLED:false}`, solo `-api` sin swagger-ui | Spec siempre activo | En producción `/v3/api-docs` da 404. Aun activo exige JWT: no se agrega a `public-paths`, y el gateway no enruta `/v3/**`. |
| Cliente `interwallets-dast` creado en runtime con `kcadm.sh` | Habilitar el password grant en `interwallets-web` o tocar `realm-interwallets.json` | `interwallets-web` tiene `directAccessGrantsEnabled: false` y tiene que seguir así. El realm también se importa en producción. El cliente de DAST solo existe en el stack efímero. |
| `deploy/scripts/compose-tests/compose.dast.yml` | Cambiar `compose.yml` | Prende springdoc, sube el rate limit del gateway y no publica puertos. Nunca se usa en la VPS. |
| Proyecto Compose propio (`interwallets-dast`) | Reusar `interwallets-deploy` | Volúmenes y red separados: el `down -v` final solo borra datos del DAST. |

**[NOTE]**
Hallazgos que definieron el diseño:
1. **Issuer.** `KC_HOSTNAME=https://auth.localhost` fija el `iss` del token. Por eso el token se puede pedir desde dentro de la red (`http://keycloak:8080`) y el gateway lo acepta igual.
2. **Rate limit.** El gateway limita por usuario (`GATEWAY_RATE_REPLENISH` 20 y `GATEWAY_RATE_BURST` 40 por defecto). Sin subirlo a 1000/2000, el escaneo activo termina en 429.
3. **Red y Caddy.** `compose.local.yml` fija la subred `172.30.250.0/24` y la IP de Caddy, `172.30.250.10`. ZAP llega a la web con `--add-host app.localhost:172.30.250.10`. ZAP no valida certificados, así que acepta la CA local de Caddy.
4. **Duración del token.** El realm emite tokens de 300 s. El cliente de DAST usa `access.token.lifespan=3600` para que el token no venza en medio del escaneo.

## 5. Implementación

**[SPEC]**
| Archivo | Contenido |
| --- | --- |
| `apps/backend/{consent,query,transfer,integration,audit}-service/build.gradle.kts` | `springdoc-openapi-starter-webmvc-api` 3.0.3. La línea 3.0.x está compilada contra Spring Boot 4.0.x; las 3.1 y posteriores apuntan a Boot 4.1/4.2. |
| `apps/backend/*-service/src/main/resources/application.yml` | `springdoc.api-docs.enabled: ${SPRINGDOC_ENABLED:false}` |
| `apps/backend/query-service/src/test/.../OpenApiDocs*Tests.java` | Con springdoc prendido: 200 con token, 401 sin token. Apagado: 404 con token. Va en query-service porque es el único que no necesita base de datos; los otros cuatro usan el mismo interruptor. |
| `deploy/scripts/compose-tests/compose.dast.yml` | `SPRINGDOC_ENABLED=true` en los 5 servicios, rate limit del gateway en 1000/2000, `caddy.ports: !reset []`. |
| `deploy/scripts/dast.sh` | Flujo completo (ver abajo). Lo usan el workflow y la corrida local. |
| `.github/workflows/dast.yml` | `workflow_dispatch` (con `active_minutes`) y corrida semanal, los lunes a las 06:00 UTC. `ubuntu-24.04`, timeout de 90 min, `contents: read`. |
| `.zap/rules.tsv` | 10037, 40042 y 10038 bloquean. 10202 se ignora (ver sección 9). |

No se tocan `deploy/compose.yml`, `realm-interwallets.json` ni el gateway.

**[SPEC]**
Flujo de `dast.sh`:
1. Verifica que `deploy/.env` tenga `APP_DOMAIN=app.localhost` y `AUTH_DOMAIN=auth.localhost`, y que ningún otro stack use la subred `172.30.250.0/24`.
2. Levanta `compose.yml` + `compose.local.yml` + `compose.dast.yml` con `--wait`. Si `DAST_SKIP_BUILD=1`, usa las imágenes ya construidas.
3. Crea el cliente `interwallets-dast` con `kcadm.sh` dentro del contenedor de Keycloak. Le da las mismas scopes y el mismo mapper de audiencia `interwallets-api` que `interwallets-web`, más el password grant. Si el cliente ya existe, lo reutiliza y rota el secreto.
4. Pide un token para `wallet.user` (scopes `openid accounts:read transfers:write`) desde un contenedor `curlimages/curl` en la red.
5. Baja `/v3/api-docs` de cada servicio a `build/reports/zap/specs/<servicio>.json`.
6. Corre `zap-baseline.py` sobre `https://app.localhost` y un `zap-api-scan.py` por servicio, con `-O http://api-gateway:8080` y un límite de escaneo activo de `DAST_ACTIVE_MINUTES`.
7. Escribe `summary.md` con las alertas por riesgo de cada informe (usa `jq`).
8. Con `trap`, al salir: si hubo error, guarda `compose-logs.txt`; después baja el stack con `down -v`, salvo que `DAST_KEEP_STACK=1`.

El workflow construye las imágenes con el mismo `docker buildx bake` que `deploy.yml` (caché de GHA, `--load` en vez de `--push`) y después llama a `dast.sh` con `DAST_SKIP_BUILD=1`. Siempre publica el resumen en la página de la corrida y el artifact `zap-reports` (30 días).

**[NOTE]**
El token no se imprime: viaja a curl por stdin (`-K -`) y a ZAP como `ZAP_AUTH_HEADER_VALUE`, heredada por nombre. En CI, además, se enmascara con `::add-mask::`. Lo mismo vale para la contraseña de `wallet.user` y el secreto del cliente. Los logs que guarda el script solo contienen secretos descartables.

## 6. Correrlo

**[SPEC]**
En CI:
1. Actions → **DAST (OWASP ZAP)** → *Run workflow*, o `gh workflow run dast.yml --ref <rama>`.
2. Descargá el artifact `zap-reports`: `web-baseline.html`, `api-<servicio>.html`, los JSON, los specs y `summary.md`.

Local (Docker Desktop y Git Bash, desde la raíz del repositorio):
1. Si no existe, creá `deploy/.env` con `deploy/scripts/generate-env.sh` y poné `APP_DOMAIN=app.localhost` y `AUTH_DOMAIN=auth.localhost`.
2. Bajá cualquier stack que use la subred `172.30.250.0/24` con `docker compose down`, sin `-v`. El script avisa si encuentra uno.
3. Corré `bash deploy/scripts/dast.sh`.
4. Los informes quedan en `build/reports/zap/`, que está en `.gitignore`.

| Variable | Efecto |
| --- | --- |
| `DAST_PROJECT` | Nombre del proyecto Compose (`interwallets-dast` por defecto). |
| `DAST_SKIP_BUILD=1` | Usa imágenes ya construidas (`IMAGE_REGISTRY`/`IMAGE_TAG` del `.env`). |
| `DAST_KEEP_STACK=1` | Deja el stack levantado al terminar. |
| `DAST_SERVICES` | Servicios a escanear, separados por espacios. |
| `DAST_ACTIVE_MINUTES` | Límite del escaneo activo por servicio (8 por defecto). |
| `ZAP_IMAGE` / `CURL_IMAGE` | Imágenes de ZAP (`ghcr.io/zaproxy/zaproxy:stable`) y curl (`curlimages/curl:8.17.0`). |

**[NOTE]**
La corrida programada solo arranca cuando `dast.yml` está en la rama por defecto (`main`). Desde una rama, el workflow se corre a mano.

## 7. Verificación

**[SPEC]**
| Comprobación | Cómo | Estado |
| --- | --- | --- |
| springdoc encendido: 200 con token, 401 sin token | `OpenApiDocsEnabledTests` | Pasa |
| springdoc apagado (producción): 404 | `OpenApiDocsDisabledTests` | Pasa |
| Los otros cuatro servicios compilan con springdoc 3.0.3 | `compileJava` | Pasa |
| El compose combinado conserva el truststore y aplica el override | `docker compose config` con los tres archivos | Pasa |
| Sintaxis del script | `bash -n` | Pasa (falta `shellcheck`) |
| `/v3/api-docs` de cada servicio responde 200 con token en el stack | Paso 5 de `dast.sh` | Revalidar en la entrega |
| El spec no sale por `https://app.localhost/v3/api-docs` ni por `api-gateway:8080/v3/api-docs` | Manual con `DAST_KEEP_STACK=1` | [?] Sin correr y sin automatizar |
| Cobertura autenticada por ruta | Revisar HTML y JSON | Pendiente de desglose |
| `dast.yml` termina en verde y publica `zap-reports` | [49960424525](https://github.com/tfe-interwallets/interwallets/actions/runs/49960424525) | Histórico sobre 1c3afd7 |

## 8. Leer los resultados

**[SPEC]**
- Si la mayoría de las respuestas son 401, el token no llegó o no tiene la audiencia `interwallets-api`.
- Si aparecen 429, faltó `compose.dast.yml`.
- Las rutas `/internal/**` del spec responden 403 en el gateway, y es lo esperado: confirma `denied-paths`.
- Para cada alerta: decidí si es real. Si lo es, registrala como hallazgo (M-07). Si es un falso positivo, marcala `IGNORE` en `.zap/rules.tsv` con el motivo. Cuando el resultado esté limpio, pasá a `FAIL` las reglas que tienen que bloquear.
- Los códigos de salida de ZAP son: 0 o 2, OK; 1, alguna regla `FAIL`; 3, error del escaneo. El script falla si algún escaneo devuelve 1 o 3.

## 9. Pendientes

**[SPEC]**
- Conservar los seis informes comparables con la revisión, las reglas y el perfil de la entrega.
- Automatizar en `dast.sh` la comprobación de que el spec no sale por la web ni por el gateway (sección 7).
- Repetir el DAST con las transferencias activas (`compose.transfer*.yml`).
- Confirmar la corrección de 40042 en una nueva corrida. La de 10037 ya consta en la [comparación de informes](results/oe4/2026-12-22-merged-ci/zap-comparison.md).
- Confirmar sobre la revisión integrada la [CSP con nonce](implementation/content-security-policy.md) que corrige 10038, incluidas las páginas privadas con sesión.
- Confirmar en una nueva corrida que 90004 y 100001 desaparecen de los API scans (ver la corrección de abajo). Después se puede pasar 90004 a `FAIL`: en la web ya queda cubierta con COEP `require-corp` (entrada 1.4.0 del historial).
- Aplicar los errores en `application/problem+json` a query, transfer, integration y audit (`spring.mvc.problemdetails.enabled`). Cambia el formato de sus errores de validación, así que hay que revisarlo servicio por servicio.

**[SPEC]**
Corrección del 23/12/2026 de 90004 y 100001 en la API (corrida `zap-reports`, `api-consent-service`):
- **90004 (CORP).** `common-security` agrega `Cross-Origin-Resource-Policy: same-origin` en las dos cadenas de Spring Security: la reactiva del gateway, que cubre también las respuestas reenviadas, y la servlet de los servicios, como defensa en profundidad. El BFF llama al gateway desde el servidor, así que el header no lo bloquea.
- **100001 (Unexpected Content-Type).** Las 12 instancias eran páginas de error en `text/html`, porque ZAP pide `Accept: text/html`. En `/` y `/api` el 404 lo arma el gateway. En `/api/consent/**` son 404 y 405 de consent-service, que muestra la página whitelabel. El gateway responde sus errores con `ProblemJsonErrorHandler`, que devuelve `application/problem+json` sin mensaje ni traza. consent-service activa `spring.mvc.problemdetails.enabled` y apaga la página whitelabel.
- **Pruebas.** `GatewaySecurityTests` (sin Docker) y `ConsentProviderApiTests` (Testcontainers) piden con `Accept: text/html` y comprueban `application/problem+json` y CORP.

**[SPEC]**
Decisión del 23/12/2026: ZAP 10202 (*Absence of Anti-CSRF Tokens*) pasa a `IGNORE` en `.zap/rules.tsv`.
- **Motivo:** la regla solo busca un campo de token en el HTML. Todos los formularios de la web son Server Actions, y Next.js las protege comprobando que `Origin` coincida con `Host` o `X-Forwarded-Host`, no con tokens. OWASP y ASVS 5 (3.5.1) aceptan esa comprobación. Las tres instancias son el formulario de acceso, cuya acción solo redirige a Keycloak; Auth.js valida `state` y PKCE al volver.
- **Cuándo revisarla:** si se agrega un formulario que no sea Server Action, o si cambia la comprobación de origen de Next.js, 10202 vuelve a `WARN`.
- **Evidencia:** la [protección CSRF por superficie](results/oe4/2026-12-22-merged-ci/csrf-review.md) incluye las pruebas del build real y el control de origen del BFF.

**[NOTE]**
Mejoras posibles, sin compromiso:
- Fijar la versión de `ZAP_IMAGE` en lugar de `stable`, para que la evidencia sea reproducible. Los informes de ZAP igual registran la versión usada.
- Si el stack queda levantado (`DAST_KEEP_STACK=1`) y se vuelve a correr, `kcadm update` rota el secreto pero no actualiza las scopes ni el mapper del cliente. Si cambian, hay que bajar el stack antes.

## 10. Diferencias con el plan original

**[NOTE]**
| Plan (m01 v1.0.0) | Implementado | Motivo |
| --- | --- | --- |
| Red `interwallets-deploy_default` | Proyecto `interwallets-dast`, red `interwallets-dast_default` | No mezclar volúmenes con el stack de deploy local; `down -v` es seguro. |
| Caddy con 80/443 publicados | `ports: !reset []` | Puede convivir con un stack de deploy que ya ocupe esos puertos. |
| springdoc "última 3.0.x" | 3.0.3 | Es la última de la línea para Boot 4.0.x. |
| Token con `replacer` en `-z` | `ZAP_AUTH_HEADER_VALUE` | El token no aparece en la línea de comandos. |
| Timeout del job: 60 min | 90 min y límite de escaneo activo por servicio | La construcción de las imágenes y cinco escaneos activos no entran en 60 min. |
| Test en cada servicio o en `consent-service` | En `query-service` | No necesita base de datos. |
| Logs de Compose como paso aparte del workflow | `compose-logs.txt` dentro de `zap-reports` | El `trap` baja el stack antes de que el workflow pueda leer los logs. |

## 11. Historial de cambios

**[NOTE]**
- 1.6.0 · Serie de DAST sobre la revisión integrada y protección CSRF documentada por superficie, con control de origen en el BFF.
- 1.5.0 · CORP en las respuestas de la API (90004) y errores en `application/problem+json` en el gateway y consent-service (100001).
- 1.4.0 · Caddy añade `Cross-Origin-Embedder-Policy: require-corp` en el sitio de la app (90004 en el baseline web). La CSP solo permite subrecursos del mismo origen, así que COEP no bloquea nada, y la navegación a Keycloak no se ve afectada.
- 1.3.0 · CSP con nonce en la web. 10038 pasa a bloquear. Caddy añade `Permissions-Policy`, COOP y CORP en la app (10063 y 90004). 10202 pasa a `IGNORE` con motivo y condición de revisión.
- 1.2.0 · Integración parcial de #58. Se mantiene visible 10202 y queda pendiente decidir el riesgo residual de CSP.
- 1.1.0 · Unificación con el plan M-01: trazabilidad, contexto, hallazgos, flujo del script, verificación, pendientes y diferencias con el plan.
- 1.0.0 · Primera versión: baseline web, API scan autenticado por servicio y workflow semanal.
