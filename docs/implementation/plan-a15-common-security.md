# Plan A-15: `common-security` como auto-configuración
**Version 1.1.0** · InterWallets · 2026-12-11

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como el diseño a implementar. Leé `[BUG]` como el problema que resuelve. Leé `[NOTE]` si necesitás contexto. Origen: [consent-service-architecture-proposal](consent-ms-build1/consent-service-architecture-proposal.md), A-15 / P6 punto 18.

---

## 1. Problema

**[BUG]**
- `SecurityConfig` está copiado 6 veces: 5 servicios servlet y el api-gateway reactivo. Las 5 copias servlet son idénticas salvo la de consent, que expone `tokenValidator` público para los tests.
- El módulo `common-security` no tiene `src/` ni está registrado en `settings.gradle.kts`.

## 2. Diseño

**[SPEC]**
Módulo `apps/backend/common-security` (`java-library`), paquete `com.interwallets.common.security`:

| Clase | Rol |
|---|---|
| `AudienceValidator` | Exige `app.security.audience` en `aud` (RNF-37) |
| `JwtValidation.validator(issuer, audience)` | Expiración, nbf, issuer y audiencia. Es público para que los tests lo reutilicen |
| `KeycloakAuthorities` | `scope` (string separado por espacios o lista) → `SCOPE_*`; `realm_access.roles` → `ROLE_*` |
| `CommonSecurityProperties` (`app.security`) | `audience` (obligatoria), `public-paths` y `denied-paths` (extra) |
| `ServletSecurityAutoConfiguration` | `SecurityFilterChain` stateless, `JwtDecoder` perezoso (`SupplierJwtDecoder`), `@EnableMethodSecurity` |
| `ReactiveSecurityAutoConfiguration` | Equivalente WebFlux para el gateway, `@EnableReactiveMethodSecurity` |

- Las dos auto-configuraciones se registran en `META-INF/spring/...AutoConfiguration.imports` y se ordenan **antes** que las de seguridad de Spring Boot.
- Todos los beans llevan `@ConditionalOnMissingBean`: un servicio puede reemplazar la cadena, el decoder o el conversor declarando el suyo, y los tests siguen inyectando su `JwtDecoder` `@Primary`.
- `/actuator/health`, `/actuator/health/**` y `/actuator/info` son siempre públicos. El gateway agrega por configuración `public-paths: [/fallback]` y `denied-paths: [/internal/**, /sim-admin/**]`.

## 3. Pasos

**[SPEC]**
1. `settings.gradle.kts`: incluir `backend:common-security`.
2. `common-security/build.gradle.kts`, clases, `AutoConfiguration.imports` y tests unitarios (autoridades, audiencia).
3. Los 6 servicios dependen de `project(":backend:common-security")` y se borran sus `SecurityConfig`.
4. `api-gateway/application.yml`: `public-paths` y `denied-paths`.
5. `TestJwt` de consent-service usa `JwtValidation.validator`.
6. `./gradlew test` de los módulos afectados.

## 4. Fuera de alcance

**[NOTE]**
- Se integra en un **PR separado** del de consent-service: toca los seis servicios y se revisa por su cuenta.
- `HealthSecuredController` y el builder de `ProblemDetail` comunes (P6 punto 19).
- Test ArchUnit (P6 punto 20).

## 5. Historial de cambios

**[NOTE]**
- 1.1.0 · Se integra en un PR separado del de consent-service.
- 1.0.0 · Plan inicial.
