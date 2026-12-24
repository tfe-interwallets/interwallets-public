# OE4 · E3 sobre la revisión integrada
**Version 1.1.0** · InterWallets · 22/12/2026 (Argentina)

Continúa el [dictamen de E3](../2026-12-22/security-evidence.md) y la [guía de continuidad](../README.md). Los ensayos anteriores se conservan sin cambios.

---

## AI READING INSTRUCTION

Leé `[SPEC]` para los resultados, `[BUG]` para lo que bloquea, `[NOTE]` para el alcance y `[?]` para las decisiones del equipo.

---

## 1. Revisión candidata

**[SPEC]**
PR #62 integrado en main como **4b6441e** el 22/12/2026. El árbol es idéntico al de la cabeza del PR (be7ce44), así que los análisis del PR valen para la revisión integrada. main avanzó a 7a82a89, que solo añade documentación de OE6. La rama `test/e3-verification` parte de 7a82a89, con cambios sin confirmar.

## 2. Resultado por bloque

**[SPEC]**
| Bloque | Resultado | Evidencia |
|---|---|---|
| RNF-45 · SonarQube | Compuerta superada en el PR | [ci-evidence.csv](ci-evidence.csv) |
| RNF-45 · Dependency-Check | Informe real publicado en HTML, JSON y SARIF. 327 dependencias, 0 abiertas, 13 suprimidas por un único falso positivo | [dependency-check-summary.csv](dependency-check-summary.csv) |
| RNF-45 · OSV | 1056 paquetes sin incidencias. parse5 8.1.1 | [ci-evidence.csv](ci-evidence.csv) |
| RNF-44 · Gitleaks | Sin detecciones en el PR (4 commits), en el push (1 commit) y en el **historial completo (221 commits)** | [ci-evidence.csv](ci-evidence.csv) |
| RNF-44 · Endpoints | 12 superficies clasificadas en públicas, autenticadas, internas y de administración | [endpoint-inventory.csv](endpoint-inventory.csv) |
| RNF-44 · Secretos | Inventario por consumidor, origen y efecto de rotar, sin valores | [secrets-inventory.csv](secrets-inventory.csv) |
| CSRF | Origen comprobado en las Server Actions (build real) y nuevo control en POST y DELETE del BFF | [csrf-review.md](csrf-review.md), [csrf-tests.csv](csrf-tests.csv) |
| ZAP | 0 altas. 5 medias, como en la línea base. 10037 cerrada | [zap-comparison.md](zap-comparison.md), [zap-rules.csv](zap-rules.csv) |
| ASVS | 3.5.1, 13.1.4 y 15.2.1 pasan a parcial local | [asvs-update.csv](asvs-update.csv) |

**[BUG]**
El DAST de la revisión integrada falla por 40042 en el health del gateway. La exposición se redujo al estado, pero la regla está en `FAIL`. Hay que [decidir](zap-comparison.md) entre un puerto de gestión interno y pasar la regla a `WARN`. Mientras tanto, el DAST semanal seguirá fallando.

**[NOTE]**
- RNF-45: no quedan altos ni críticos abiertos en Dependency-Check, OSV ni ZAP para 4b6441e. Las lagunas de incrementos anteriores siguen registradas en el [dictamen anterior](../2026-12-22/security-evidence.md).
- Gitleaks en un push a main revisa un solo commit. Con squash merge, ese commit contiene todo el PR. El análisis semanal y el manual recorren el historial completo.
- Los artefactos de Dependency-Check y ZAP caducan a los 30 días (hacia el 21/01/2027). Esta carpeta guarda los resúmenes saneados. Los informes completos no se versionan.

## 3. Pendiente

**[?]**
- Equipo: alcance ASVS (L2 general y L3 en transferencias, o selección por amenaza), tratamiento de 40042 y de 10202, y calendario de rotación de secretos.
- SonarQube: copiar desde SonarCloud las condiciones de la compuerta y las incidencias de código nuevo y global. El proyecto no es público y el registro del trabajo solo muestra el resultado.
- Repetir el DAST cuando se integren esta rama y `fix/web-csp`.

**[NOTE]**
Actualización del 24/12/2026. Esta serie es anterior a #65, y sus resultados se conservan como se midieron. #65 resolvió después tres puntos que aquí y en los documentos enlazados figuran como pendientes:
- 40042: el Actuator del gateway pasa a un puerto de gestión interno, la opción recomendada en la comparación.
- 10038: la web envía una CSP con nonce y la regla pasa a `FAIL`.
- 10202: la regla pasa a `IGNORE`, con motivo y condición de revisión en [security-dast.md](../../../security-dast.md).

Falta confirmar estos cambios con una nueva corrida del DAST.

## 4. Historial

**[NOTE]**
- 1.1.0 · Nota sobre los puntos resueltos por #65.
- 1.0.0 · Evidencia de CI, inventarios de RNF-44, protección CSRF y comparación de ZAP sobre la revisión integrada.
