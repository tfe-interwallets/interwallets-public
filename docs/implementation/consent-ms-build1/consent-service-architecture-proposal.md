# consent-service: propuesta de reestructuración
**Version 1.11.0** · InterWallets · 2026-12-13

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como la propuesta. Leé `[BUG]` como malas prácticas detectadas. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como decisión pendiente del equipo. Es un análisis del commit `861779c` (feat(consent): vinculación de proveedores con estados de enlace). P1, los puntos 5 y 6 de P2, P4 (opción pragmática) y P5 (puntos 15–17) están aplicados; P3 se probó y se revirtió; el punto 14 de P5 y A-06 siguen pendientes (ver §6). El estado de cada mala práctica está en la tabla de §2.

---

## 1. Base del análisis

**[NOTE]**
- Commit `861779c`: 42 archivos, +1830 líneas, casi todo en `apps/backend/consent-service`.
- Criterios tomados de los skills listados en `skills-lock.json`: `java-springboot`, `api-design-principles`, `architecture-patterns` (Clean/Hexagonal), `error-handling-patterns`, `microservices-patterns`. Están en el lock pero **no instalados en disco**; se aplicaron sus criterios conocidos, no el texto del skill.
- Lo que está bien no se repite acá (ver [consent-service-v1-review](consent-service-v1-review.md)): entidades con métodos de transición, `Clock` inyectado, índice único parcial + `@Version`, ProblemDetail RFC 9457, puertos para catálogo y cuentas, tests con Testcontainers.

## 2. Malas prácticas detectadas

**[BUG]**
Estado al 2026-12-13: 10 resueltas, 1 a medias, 2 con TODO en el código, 1 omitida y 3 pendientes.

| # | Severidad | Problema | Dónde | Estado |
| --- | --- | --- | --- | --- |
| A-01 | Alta | **Paquetes planos por capa.** `application/` mezcla servicio, puertos, modelos de lectura, enums y excepciones (9 archivos sin subpaquetes). `api/` mezcla controladores reales, DTOs, una excepción y el controlador mock. Al crecer, cada capa se vuelve un cajón de sastre | `api/`, `application/`, `domain/` | ✅ Resuelta (P1) |
| A-02 | Alta | **La capa de aplicación depende de infraestructura.** `ProviderLinkService` importa los repositorios Spring Data de `infrastructure.persistence`. Rompe la regla de dependencias (hacia adentro) y es inconsistente: para catálogo y cuentas sí hay puertos (`ProviderDirectory`, `ProviderAccountsPort`), para persistencia no | `ProviderLinkService.java` imports | ✅ Resuelta (P4 pragmática) |
| A-03 | Alta | **`api` depende de `infrastructure.mock`.** `WalletController` usa `MockWalletStore` directamente | `api/WalletController.java` | 🟡 A medias: aislado en `api/mock` detrás del flag; se va al apagar el mock (B-14) |
| A-04 | Media | **Servicio "dios" (275 líneas).** `ProviderLinkService` hace comandos (link/revoke/renew), consultas (list/activeAccounts), armado de vista (`state`), vencimiento diferido, auditoría y truncado de tiempo | `ProviderLinkService.java` | 📝 TODO en `ProviderLinkService` (división probada y revertida) |
| A-05 | Media | **Reglas de dominio en el servicio (dominio anémico).** "Consentimiento activo que cubre el scope" está duplicado en `doLink` y `activeAccounts`. "Si está LINKED y el consentimiento venció → expirar" vive en `state()`. Son invariantes del agregado, no orquestación | `ProviderLinkService.doLink`, `activeAccounts`, `state` | ✅ Resuelta (P2 punto 5): `Consent.authorizes(scope, now)` y `ProviderLink.expireIfLapsed(...)` |
| A-06 | Media | **Una consulta escribe** (CQS). `list()` y `state()` llaman `link.expire()` y auditan. Ya listado como B-08; acá importa porque impide separar lectura/escritura | `ProviderLinkService.state` | ⏳ Pendiente (= B-08) |
| A-07 | Media | **Regla de autorización en el controlador.** El chequeo "TRANSFER exige `transfers:write`" se hace a mano (`hasAuthority`) e inyecta `Jwt` y `Authentication` a la vez | `ConsentProviderController.link` | ✅ Resuelta: bean `ConsentAuthorization` usado desde `@PreAuthorize` |
| A-08 | Media | **Parseo/validación de `scope` duplicado** en dos controladores con `ConsentScope.parse(...).orElseThrow(InvalidScopeException)`. No se usa Bean Validation ni un `Converter` | `ConsentProviderController`, `InternalConsentController` | ✅ Resuelta: `ConsentScope.require`; `InvalidScopeException` pasa a `domain/consent` |
| A-09 | Media | **Excepciones sin jerarquía.** 4 `RuntimeException` sueltas en 3 paquetes (`api`, `application`, `domain`); el handler mapea una por una con códigos como strings literales. El handler se acota con `assignableTypes` (lista de clases a mantener a mano) | `ConsentExceptionHandler` | ✅ Resuelta (P2) |
| A-10 | Media | **Configuración con `@Value` suelto** (`app.consent.ttl`, `app.consent.mock-enabled` repartidos). `java-springboot` recomienda `@ConfigurationProperties` tipadas y validadas | `ProviderLinkService`, `WalletController`, `MockWalletStore` | ✅ Resuelta: `ConsentProperties` (`app.consent.ttl`); el flag del mock sigue como condición |
| A-11 | Baja | **`ConsentResponses` contiene un request** (`LinkRequest`). Clase contenedora de records anidados: nombre engañoso y difícil de navegar | `api/ConsentResponses.java` | ✅ Resuelta (P1) |
| A-12 | Baja | **API asimétrica.** Vincular es `POST /{id}/link` pero revocar es `DELETE /{id}` (no `/{id}/link`). El persistente es `/api/consent/...` y el mock `/api/consents/...`. `link` responde siempre 200, aunque haya creado el vínculo. `InternalConsentController` no tiene `@RequestMapping` de clase | controladores | 🟡 A medias (P5): `201` + `Location` al crear, `status`/`scope` como enums con `@JsonValue` y `@RequestMapping` de clase aplicados. La simetría de rutas (`DELETE .../link`) sigue pendiente porque la web consume `DELETE /api/consent/providers/{id}` (B-14/B-15) |
| A-13 | Baja | **Auditoría acoplada al servicio** (método estático con logger). Para pasar a outbox (B-02) hay que tocar el servicio en vez de cambiar una implementación | `ProviderLinkService.audit` | ⏭️ Omitida: auditoría provisional, marcada `[AUDITORIA-PENDIENTE]` |
| A-14 | Baja | `ProviderCatalog` es a la vez directorio (puerto) y fuente de datos del adaptador de cuentas; datos sintéticos en un bloque `static` | `infrastructure/catalog` | ⏳ Pendiente (baja prioridad) |
| A-15 | Media (transversal) | **`SecurityConfig` copiado 6 veces** (los 5 servicios y el api-gateway) con diferencias mínimas (consent agregó `tokenValidator` público, el resto no). `HealthSecuredController` copiado 4 veces. El módulo `common-security` existe pero **no tiene `src/`** ni lo referencia ningún `build.gradle.kts` | `*/infrastructure/security/SecurityConfig.java` | ✅ Resuelta (P6): `SecurityConfig` y `HealthSecuredController` viven en `common-security`; el gateway desactiva el probe compartido y conserva el suyo reactivo (`app.health-secured.enabled=false`) |
| A-16 | Media (repo) | **Salida de compilación versionada.** `apps/backend/api-gateway/bin/` tiene 15 archivos en git (incluye `.class`), aunque `.gitignore` ya ignora `apps/backend/**/bin/`. El commit modificó `bin/main/application.yml` | `api-gateway/bin/` | ✅ Resuelta (P1) |

## 3. Estructura propuesta

**[SPEC]**
Se mantienen las cuatro capas que usan todos los servicios (`api`, `application`, `domain`, `infrastructure`) para no romper la convención del monorepo, pero cada una se divide por responsabilidad. Las flechas de dependencia van solo hacia adentro: `api → application → domain`, e `infrastructure → application/domain`.

```
com.interwallets.consent
├── api
│   ├── provider/            ConsentProviderController
│   │   └── dto/             ProviderView, AccountView, ProvidersResponse, LinkRequest  (1 record por archivo)
│   ├── internal/            InternalConsentController
│   ├── health/              HealthSecuredController   (o se va a common-security, A-15)
│   ├── error/               ConsentExceptionHandler, ConsentErrorCode
│   ├── support/             ConsentScopeConverter (String → ConsentScope, A-08)
│   └── mock/                WalletController, WalletResponses   [MOCK, detrás del flag]
├── application
│   ├── link/                LinkProviderUseCase, RevokeLinkUseCase, RenewConsentUseCase   (comandos)
│   ├── query/               ProviderStatusQuery, ActiveAccountsQuery                      (lecturas)
│   ├── model/               ProviderState, LinkState, ProviderInfo
│   ├── port/out/            ProviderDirectory, ProviderAccountsPort, ConsentAuditPort,
│   │                        ProviderLinkStore (o los repositorios, ver §4)
│   └── exception/           LinkNotFoundException, UnknownProviderException
├── domain
│   ├── link/                ProviderLink, ProviderLinkStatus, InvalidLinkTransitionException
│   ├── consent/             Consent, ConsentScope
│   ├── account/             LinkedAccount
│   ├── credential/          ProviderCredential
│   └── ConsentDomainException   (base de la jerarquía, A-09)
└── infrastructure
    ├── persistence/         repositorios Spring Data (+ adaptador si se usa ProviderLinkStore)
    ├── catalog/             ProviderCatalog, CatalogProviderAccountsAdapter
    ├── audit/               LogConsentAuditAdapter   [hoy]  ·  OutboxConsentAuditAdapter [futuro]
    ├── messaging/           UserDeletedEvent, UserEventsConfiguration
    ├── config/              TimeConfig, ConsentProperties (@ConfigurationProperties)
    ├── security/            SecurityConfig   (o se va a common-security)
    └── mock/                MockWalletStore   [MOCK]
```

**[NOTE]**
- Alternativa: **package-by-feature** (`consent/link/{api,application,domain,infrastructure}`). Escala mejor cuando hay varias features, pero hoy consent tiene una sola (vínculos) y el resto de servicios usa capas: no conviene ser el único distinto. [?] Revisar si aparece una segunda feature (por ejemplo credenciales del proveedor).
- El mock queda agrupado en `api/mock` + `infrastructure/mock` y apagado por flag, sin borrarse.

## 4. Cambios concretos, por prioridad

**[SPEC]**

### P1 · Bajo riesgo, solo mover (sin cambio de comportamiento) · ✅ aplicado
1. Crear los subpaquetes de §3 y mover clases (A-01). Los tests no cambian salvo imports.
2. Partir `ConsentResponses` en un record por archivo dentro de `api/provider/dto` (A-11).
3. Mover `WalletController` y `WalletResponses` a `api/mock` y acotar `ConsentExceptionHandler` con `basePackages = "...api.provider", "...api.internal"` en lugar de `assignableTypes` (A-03, A-09).
4. Sacar `api-gateway/bin/` del índice: `git rm -r --cached apps/backend/api-gateway/bin` (A-16).

### P2 · Dominio más rico (cambio interno, mismo contrato)
5. Llevar las reglas al dominio (A-05):
   - `Consent.authorizes(ConsentScope required, Instant now)` = activo y cubre el scope. Reemplaza las dos copias.
   - `ProviderLink.expireIfLapsed(Optional<Consent> current, Instant now)` o un servicio de dominio `LinkLifecycle`.
6. ✅ Jerarquía de excepciones (A-09): `ConsentDomainException(code)` como base, con `NotFound`/`Conflict`/`BadRequest` como subtipos; `ConsentErrorCode` enum con `status` y `slug`; el handler mapea por tipo base y deja de crecer con cada excepción.
7. `ConsentScopeConverter` (Spring `Converter<String, ConsentScope>`) registrado en MVC; controladores reciben `ConsentScope` directamente; el valor inválido cae en el handler como 400 (A-08). `InvalidScopeException` deja de existir en `api`.
8. `ConsentProperties` record con `@ConfigurationProperties("app.consent")` y `@Validated` (`ttl`, `mockEnabled`) (A-10).

### P3 · Separar responsabilidades del servicio
9. Extraer `ConsentAuditPort` con `LogConsentAuditAdapter` (hoy) y dejar preparado `OutboxConsentAuditAdapter`, elegible por propiedad (A-13). Así el paso a outbox (B-02) no toca la lógica.
10. Partir `ProviderLinkService` en comandos (`link`, `revoke`, `renew`) y consultas (`list`, `activeAccounts`) (A-04). El armado de `ProviderState` pasa a un `ProviderStateAssembler`. [?] Elegir entre clases por caso de uso o dos servicios (`ProviderLinkCommands` / `ProviderLinkQueries`); para el tamaño actual alcanza con dos.
11. Que la lectura no escriba (A-06): derivar el estado `EXPIRED` al leer y persistirlo en los comandos o en un job, como ya sugiere B-08. Depende de la decisión de auditoría.
12. Mover la regla "TRANSFER exige `transfers:write`" fuera del controlador (A-07): un bean de autorización (`@PreAuthorize("@consentAuthz.canGrant(authentication, #body)")`) o validarla en el caso de uso recibiendo los scopes del token.

### P4 · Persistencia detrás de puerto (decisión de arquitectura)
13. Resolver A-02. Dos opciones:
    - **Pragmática:** mover las interfaces `*Repository` (Spring Data) a `domain/<agregado>/` y tratarlas como puertos. Mínimo cambio; el dominio queda acoplado a Spring Data, cosa que ya pasa con JPA en las entidades.
    - **Hexagonal estricta:** puerto `ProviderLinkStore` en `application/port/out` con métodos de negocio (`currentLink`, `latestLink`, `linksOf`), implementado por un adaptador en `infrastructure/persistence` que usa Spring Data. Más código, pero el servicio deja de conocer nombres como `findFirstByLinkIdAndRevokedAtIsNullOrderByGrantedAtDesc`.
    - Recomendación: la **estricta solo para `ProviderLink`/`Consent`** (son las consultas con nombres largos y semántica de negocio); el resto, pragmática. Registrarlo como ADR.

### P5 · API (cambia el contrato: coordinar con la web)
14. Simetría de rutas (A-12): `POST /api/consent/providers/{id}/link` · `DELETE /api/consent/providers/{id}/link` · `POST /api/consent/providers/{id}/link/renew` (o `:renew`).
15. `201 Created` cuando `link` crea el vínculo y `200` cuando ya existía (`ResponseEntity`).
16. Exponer `status` y `scope` como enums con `@JsonValue` en los DTO para que OpenAPI documente los valores posibles.
17. `@RequestMapping("/internal/consent")` a nivel de clase en `InternalConsentController`.

### P6 · Transversal al backend
18. Implementar `common-security` como auto-configuración (`SecurityFilterChain`, `JwtDecoder` perezoso, `AudienceValidator`, conversor de scopes y roles de Keycloak, `tokenValidator` público para tests) y que los 5 servicios lo usen (A-15). Hoy cualquier arreglo de seguridad hay que replicarlo a mano en cinco lugares (ya pasó: solo consent tiene `tokenValidator`).
19. Llevar `HealthSecuredController` y el builder de `ProblemDetail` (`urn:interwallets:<servicio>:<código>`) a un módulo común.
20. Agregar un test de arquitectura con **ArchUnit** que falle si `application` importa `infrastructure` o `api` importa `infrastructure`, para que la estructura no se degrade.

## 5. Orden sugerido

**[NOTE]**
P1 → P2 → P3 se pueden hacer en PRs chicos, sin tocar el contrato ni la base. P4 conviene decidirlo con un ADR (skill `architecture-decision-records`). P5 espera a que la web migre del mock. P6 es independiente de consent y beneficia a todos los servicios; conviene hacerlo antes de que transfer-service crezca. Por eso P6 va en **PRs separados** del de consent-service: el punto 18 (`common-security`) ya tiene el suyo.

## 6. Estado

**[SPEC]**
- **P1 aplicado (2026-12-11), sin cambio de comportamiento ni de contrato.** 29 tests, 0 saltados, 0 fallos (Docker 29.4.3, PostgreSQL 17 en Testcontainers).
  - Clases movidas con `git mv` a los subpaquetes de §3 (`api/{provider,internal,health,error,mock}`, `application/{model,port/out,exception}`, `domain/{link,consent,account,credential}`). `ProviderLinkService` queda en la raíz de `application` hasta P3. `ProviderLinkLifecycleTests` pasa a `domain/link`.
  - `ConsentResponses` partido en `api/provider/dto/{ProviderView,AccountView,ProvidersResponse,LinkRequest}`.
  - Visibilidad: `ProviderView.of`, `AccountView.of`, `LinkState.of` y `ProviderState.notLinked` pasan a `public` porque se usan desde otro paquete.
  - `ConsentExceptionHandler` usa `basePackageClasses` (paquetes `api.provider` y `api.internal`) en lugar de `assignableTypes`.
  - `apps/backend/api-gateway/bin/` sacado del índice de git (`git rm --cached`); los archivos siguen en disco y `.gitignore` ya los excluye.
- `InvalidScopeException` quedó en `api/error`; desaparece en P2 con el `ConsentScopeConverter`.
- **P2 · punto 6 aplicado (2026-12-11), sin cambio de contrato.** 30 tests, 0 saltados, 0 fallos.
  - `domain/error/ConsentErrorCode`: los cinco errores del servicio con su tipo (`NOT_FOUND`, `CONFLICT`, `INVALID_INPUT`), sin depender de HTTP. El código para el cliente es el nombre de la constante en minúsculas: mismos `type` y `title` que antes.
  - `domain/error/ConsentException`: base abstracta; `LinkNotFoundException`, `UnknownProviderException`, `InvalidLinkTransitionException` e `InvalidScopeException` la extienden con su código.
  - `ConsentExceptionHandler`: un método para `ConsentException` y otro para `OptimisticLockingFailureException` (de Spring); la traducción tipo → status HTTP está en un solo `switch`.
  - `ConsentErrorCodeTests` fija los códigos y sus tipos: renombrar una constante rompe el test en lugar de cambiar el contrato.
- **P3 · división de `ProviderLinkService`: probada y revertida (2026-12-11).** Se aplicaron las opciones A (`ConsentAccessService` para `/internal/consent/accounts`) y D (`ProviderLinkLookup`, `ConsentClock`, reglas en las entidades). El servicio bajó solo de 275 a 238 líneas a cambio de tres clases nuevas: la mayor parte de su tamaño es Javadoc, auditoría provisional y el reintento ante la carrera concurrente, que no se reducen dividiendo. Decisión del equipo: revertir y dejar un `TODO refactor` en `ProviderLinkService` con lo que sí vale la pena: llevar a las entidades la regla duplicada de "consentimiento activo que cubre el scope" y el vencimiento diferido. **Hecho en la etapa 3 (A-05)**: `Consent.authorizes(scope, now)` y `ProviderLink.expireIfLapsed(linked, now)`.
- **P4 · opción pragmática aplicada (2026-12-11), sin cambio de comportamiento.** 30 tests, 0 saltados, 0 fallos. Las cuatro interfaces Spring Data pasan de `infrastructure/persistence` al paquete de su agregado: `domain/link/ProviderLinkRepository`, `domain/consent/ConsentRepository`, `domain/account/LinkedAccountRepository` y `domain/credential/ProviderCredentialRepository`. `infrastructure/persistence` desaparece. `application` ya no importa nada de `infrastructure`; a cambio, el dominio depende de Spring Data, como ya dependía de JPA por las entidades. No se agregaron puertos ni adaptadores.
- **P5 · aplicado en la etapa 3 (2026-12-13), sin romper la web.**
  - Punto 15: `link` crea con `201` y `Location: /api/consent/providers/{providerId}`; sigue siendo idempotente (un vínculo existente devuelve el `ProviderView` con `200`).
  - Punto 16: `ProviderView.status` y `ProviderView.scope` son enums (`LinkState`, `ConsentScope`) con `@JsonValue`, así el JSON conserva `not_linked|linked|expired|revoked` y `READ|TRANSFER|null`.
  - Punto 17: `@RequestMapping("/internal/consent")` en la clase de `InternalConsentController`; el método queda como `@GetMapping("/accounts")`.
  - Punto 14 (simetría de rutas) **no** se hace ahora: la web consume `DELETE /api/consent/providers/{id}` (B-14/B-15). Queda para cuando la web se actualice; el BFF conserva esa ruta en su allowlist.
- **P6 · punto 18 implementado (2026-12-11) en un PR separado, fuera del PR de consent-service.** Toca los seis servicios (api-gateway incluido), así que se revisa e integra por su cuenta. Diseño y pasos en [plan-a15-common-security](plan-a15-common-security.md).
- **P6 · punto 19 aplicado en la etapa 3 (2026-12-13):** el `HealthSecuredController` compartido se registra por auto-configuración en `common-security` (`@ConditionalOnMissingBean`, nombre del servicio desde `spring.application.name`) y se borraron las cinco copias. El gateway es WebFlux: un método con `@PreAuthorize` debe devolver un `Publisher`, así que desactiva el probe compartido (`app.health-secured.enabled=false`) y conserva el suyo con `Mono`.
- **P6 · punto 20 aplicado como piloto en consent-service (2026-12-13):** `ConsentArchitectureTests` con `archunit-junit5` 1.5.1 falla si `domain` importa `application`/`api`/`infrastructure`, si `application` importa `infrastructure` o si `api` importa `infrastructure` (se excluye `api.mock`, que todavía usa `MockWalletStore` hasta apagar el mock, B-14).
- Punto 9 (auditoría a un puerto) omitido: la auditoría es provisional mientras audit-service no consuma eventos y ya está marcada con `[AUDITORIA-PENDIENTE]`.

## 7. Historial de cambios

**[NOTE]**
- 1.11.0 · Etapa 3: A-05 y P5 (puntos 15–17) aplicados; P6 puntos 19 y 20 (piloto ArchUnit) aplicados; A-12 queda a medias (simetría de rutas pendiente).
- 1.10.0 · P6 punto 18 se integra en un PR separado; documento movido a `consent-ms-build1/`.
- 1.9.0 · A-15 parcial: `common-security` reemplaza los seis `SecurityConfig` (P6 punto 18).
- 1.8.0 · A-07, A-08 y A-10 resueltas.
- 1.7.0 · Columna de estado en la tabla de malas prácticas; A-15 corregido a 6 copias.
- 1.6.0 · P5 dejado como TODO en el código.
- 1.5.0 · P4 (opción pragmática) aplicado.
- 1.4.0 · P3 revertido; queda un `TODO refactor` en `ProviderLinkService`.
- 1.3.0 · P3: división de `ProviderLinkService` (A + D) aplicada; punto 9 omitido.
- 1.2.0 · P2 punto 6 (jerarquía de excepciones) aplicado.
- 1.1.0 · P1 aplicado.
- 1.0.0 · Análisis de arquitectura del commit `861779c`.
