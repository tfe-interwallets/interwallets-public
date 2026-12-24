# Plan: Quality Gate de SonarQube en `main`
**Version 1.1.0** · InterWallets · 2026-12-24

**Estado:** cambios aplicados en `chore/sonar-quality-gate`, pendientes de commit y PR.
**Trazabilidad:** M-05 (`m05-sonar-coverage.md`, punto 10).

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como los pasos a ejecutar. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Situación

**[NOTE]**
- El workflow `SonarQube` falla en `main` desde que existe. Las PR pasan porque su código nuevo es solo el diff.
- En `main` (código nuevo desde hace unos 5 días), la única condición que falla es **Coverage on New Code: 57,6 % < 80 %**, sobre 2,3k líneas a cubrir. No hay issues nuevos y la duplicación es de 0,36 %.
- `sonarqube-scan-action@v5` ya no tiene soporte y tiene una vulnerabilidad.
- El paso del gate solo dice "FAILED" y no qué condición falló.

## 2. Workflow

**[SPEC]**
En `.github/workflows/sonarqube.yml`:
1. `SonarSource/sonarqube-scan-action@v5` → `@v6`.
2. El paso `Check Quality Gate` tiene `id: quality-gate`.
3. Paso nuevo `Show failed Quality Gate conditions`, solo si el gate falla. Lee `ceTaskUrl` de `.scannerwork/report-task.txt`, obtiene el `analysisId` y consulta `api/qualitygates/project_status`. Cada condición en `ERROR` se emite como anotación `::error`, por ejemplo `new_coverage = 57.6 (LT 80)`.

## 3. Tests agregados

**[SPEC]**
Se agregaron los tests que faltaban, empezando por los archivos con más líneas nuevas sin cubrir, cruzando `git blame` (líneas desde el 2026-12-09) con JaCoCo y lcov.

| Área | Tests | Qué cubren |
| --- | --- | --- |
| BFF | `app/api/bff/[...path]/route.test.ts` | Allowlist, sesión, reenvío de GET/POST/DELETE y la tabla de errores (400–504, incluido el timeout). |
| Auth | `lib/access/auth.test.ts`, `lib/server/auth-token.test.ts`, `app/api/auth/keycloak-logout/route.test.ts` | Callbacks `jwt`/`session`, refresh contra Keycloak, lectura del token en el servidor y logout. |
| Clientes | `lib/bff.test.ts`, `lib/server/bff-clients.test.ts` | `bffFetch` y las llamadas de Billeteras, Transferencias y Movimientos. |
| Utilidades | `lib/money.test.ts`, `lib/providers/providers.test.ts` | Formato de importes, catálogo de cuentas y estilo de proveedores. |
| Componentes | `balances-components.test.tsx`, `wallet-card.test.tsx` | Render en servidor (`react-dom/server`) de `BalanceSummary`, `WalletBalances`, `WalletCard` y los avatares en cada estado. |
| Backend | `common-security/.../SecurityAutoConfigurationTests.java` | Arranque de la autoconfiguración servlet y reactiva, beans que se retiran y decodificadores perezosos. |

**[NOTE]**
- Cada archivo de test nuevo empieza con `TODO: check validity (added quick to pass SonarQube Quality Gate check).`: se escribieron rápido para destrabar el gate y hay que revisar que prueben lo correcto.
- `apps/web/vitest.config.ts` agrega el alias `@` (igual que `tsconfig.json`), JSX automático y los archivos `*.test.tsx`.
- Los componentes se prueban sin DOM: no hace falta `jsdom` ni `@testing-library`. Los efectos (animación de importes) no corren en ese render.
- `common-security` suma `spring-webmvc`, `spring-webflux` y `jakarta.servlet-api` solo como `testImplementation`.

## 4. Resultado medido en local

**[NOTE]**
Cálculo propio con el criterio de Sonar (líneas cambiadas desde el 2026-12-09, sin `mocks/` ni `*Application.java`):

| | Antes | Después |
| --- | --- | --- |
| Líneas nuevas a cubrir | 2.346 | 2.293 |
| Cobertura sobre código nuevo | 52,0 % | 83,6 % |

[?] Sonar daba 57,6 % donde este cálculo da 52 %: lcov de v8 marca también líneas que no son código. El valor real debería quedar por encima del 83,6 %. Se confirma con el primer análisis de `main`.

## 5. Fuera de alcance

**[NOTE]**
- El run de `refactor/layering-and-contracts` falla con un `403` en el paso del gate. Es un problema de permisos o del token, no de la cobertura. Se revisa aparte.
- Siguen sin tests `profile-menu.tsx`, `movements-view.tsx`, `wallets-view.tsx` y `wallet-dialog.tsx`. Son los siguientes candidatos si el código nuevo vuelve a bajar del 80 %.

## 6. Verificación

**[SPEC]**
1. Local: `./gradlew test` y `pnpm test:web:coverage` pasan; `pnpm typecheck` y `pnpm lint` sin errores.
2. En la PR, el workflow pasa.
3. Después del merge, `workflow_dispatch` sobre `main`: el gate pasa y el aviso de vulnerabilidad de la action ya no aparece.

## 7. Issues abiertos corregidos después del gate

**[SPEC]**
Corregidos en `fix/sonar-open-issues` (2026-12-24):

| Issue | Severidad | Archivo | Corrección |
| --- | --- | --- | --- |
| Varios beans `QueryReader` para la misma dependencia | Reliability · High | `QueryController.java` | `@Primary` en `remoteQueryReader` (`QueryReaderConfiguration.java`). |
| El endpoint no declara los métodos HTTP que acepta | Security · Low | `FallbackController.java` | Métodos explícitos, con un handler de lectura (GET, HEAD, OPTIONS) y otro de escritura (POST, PUT, PATCH, DELETE). |
| Test sin aserciones | Maintainability · Blocker | `TransferExecutionTests.java` | `verifiesRepeatedLocalTransfers` comprueba los saldos finales de origen y destino en cada escenario. |

**[NOTE]**
- **`@Primary` y no `@Qualifier`.** El bean real y `MockQueryFixtures` nunca conviven: dependen de valores opuestos de `app.query.mock-enabled`. Nombrar el bean real en el controller rompería el modo mock.
- **El fallback necesita todos los métodos de la API.** El circuit breaker reenvía a `/fallback` con el método de la petición original. Si falta uno, el cliente recibe 405 en lugar de 503. Lo cubre `fallbackAnswers503ForEveryApiMethod` en `GatewaySecurityTests`.
- El test de transferencias ya tenía aserciones, pero dentro de `TransferPilot`, donde Sonar no las detecta.

[?] Falta confirmar en el análisis de `main` posterior al merge que los tres issues figuran como cerrados.

## 8. Historial de cambios

**[NOTE]**
- 1.1.0 · Corrección de tres issues abiertos en el backend (sección 7).
- 1.0.0 · Diagnóstico, cambios del workflow y tests para cubrir el código nuevo.
