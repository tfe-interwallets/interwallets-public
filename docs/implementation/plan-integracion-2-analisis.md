# Plan de implementación — Integración 2: Billeteras

Este documento analiza el prompt de Integración 2 contra el estado actual del repositorio y propone una secuencia concreta de implementación.

## Diagnóstico actual

La cadena ya está parcialmente preparada:

- Auth.js/Keycloak y propagación del Bearer existen.
- El BFF ya tiene rutas para:
  - `GET /api/consent/providers`
  - `POST /api/consent/providers/{id}/link`
  - `DELETE /api/consent/providers/{id}`
- Gateway y Consent Service validan issuer, audience y JWT.
- La UI de Billeteras ya tiene acciones de vincular, revocar y reactivar.
- Existen Testcontainers con PostgreSQL.
- Keycloak ya tiene configurados `accounts:read`, `wallet-user` y el audience `interwallets-api`.

Todavía no existe la implementación funcional del Consent Service: solo hay entidades, migración inicial, repositorios básicos y un endpoint de health.

## Conflictos que hay que resolver

### 1. Identidad persistida

El prompt define:

```text
user_sub VARCHAR(255)
```

Pero el repo actual usa:

```text
user_id UUID
```

Esto aparece en `ProviderLink.java`, `ProviderLinkRepository.java`, `V1__init.sql` y `query-service`, que todavía hace `UUID.fromString(jwt.getSubject())`.

La decisión correcta para Integración 2 es adoptar `String userSub` y no asumir que el `sub` de Keycloak es UUID.

### 2. Estados

El prompt define:

```text
LINKED, REVOKED, EXPIRED
```

El repo usa:

```text
ACTIVE, REVOKED, EXPIRED
```

Hay que cambiar el modelo a `LINKED`. No conviene traducir `ACTIVE` en silencio porque el contrato nuevo usa explícitamente `linked`.

### 3. Migración existente

`V1__init.sql` ya crea `provider_link`, además de `consent`, `linked_account` y `provider_credential`.

Como no sabemos si V1 ya fue ejecutada en entornos compartidos, se recomienda crear:

```text
V2__provider_link_slice.sql
```

y no editar V1.

La migración debe:

- renombrar `user_id` a `user_sub`;
- cambiar el tipo a `VARCHAR(255)`;
- transformar `ACTIVE` a `LINKED`;
- ajustar longitudes;
- agregar `created_at` y `updated_at`;
- agregar el índice único parcial para vínculos activos;
- agregar el check de `revoked_at`;
- conservar las tablas legacy necesarias para que Hibernate valide el contexto.

### 4. Estado `not_linked` en frontend

El backend debe devolver los tres proveedores siempre, incluyendo:

```json
{
  "id": "sauce",
  "status": "not_linked",
  "accounts": []
}
```

Pero `WalletConnection` actualmente solo acepta `linked` y `revoked`. Además, `WalletCard` trata cualquier estado distinto de `revoked` como vinculado.

Hay que adaptar:

- badge;
- acciones disponibles;
- cuentas;
- selección del proveedor;
- contador de estado vacío.

### 5. Estado `expired`

Se recomienda mantenerlo como estado propio:

```ts
"expired"
```

y renderizarlo visualmente como “Vencido”, aunque la acción disponible sea volver a vincular.

### 6. Compose

El `compose.yml` raíz solo levanta web y `ms-queries`. El compose backend levanta PostgreSQL, Keycloak, Kafka, Redis y Eureka.

No existe todavía el Compose mínimo del slice con:

- PostgreSQL;
- Keycloak;
- Gateway;
- Consent Service;
- Web.

Para esta integración conviene crear un compose específico o extender el de backend, dejando Kafka, Redis y Eureka fuera del camino principal.

## Plan recomendado

### Fase 0 — Cerrar decisiones de contrato

Dejar explícito:

- proveedor inicial: se recomienda `sauce`;
- `unavailable`: `string[]`, porque es lo que ya consume la UI;
- `expired`: estado visible propio;
- `accounts`: ids provenientes del catálogo o seed;
- migración segura: crear V2.

Resultado esperado: contrato congelado y sin ambigüedades.

### Fase 1 — Persistencia y dominio

Modificar Consent Service:

- `ProviderLink.userId` → `String userSub`;
- `ProviderLinkStatus.ACTIVE` → `LINKED`;
- repositorio con consultas por `userSub`;
- migración V2;
- factory o constructor para crear vínculos;
- timestamps UTC con `Instant`;
- `revokedAt` consistente con el estado.

Agregar consultas equivalentes a:

```text
findByUserSubOrderByLinkedAtDesc
findByUserSubAndProviderCodeOrderByLinkedAtDesc
findByUserSubAndProviderCodeAndStatus
```

### Fase 2 — Catálogo de proveedores

Crear `ProviderCatalog` con los tres ids:

```text
sauce
ceibo
junco
```

El catálogo debe proveer:

- id;
- nombre visible;
- cuentas simuladas;
- proveedor disponible;
- `all()`;
- `require(id)`.

No conviene hardcodear nombres en controllers ni mappers.

### Fase 3 — Casos de uso

Implementar `ProviderLinkService` con:

- `list(userSub)`;
- `link(userSub, providerId)`;
- `revoke(userSub, providerId)`.

Reglas importantes:

- siempre filtrar por `userSub`;
- validar catálogo antes de acceder a la base;
- listar todos los proveedores;
- devolver el vínculo más reciente;
- `LINKED` idempotente;
- revocación repetida idempotente;
- no borrar filas;
- revincular crea una nueva fila;
- manejar la carrera de dos POST mediante retry fuera de la transacción.

Para el retry, separar la operación en una transacción propia:

```text
link()
  -> tryLinkInTransaction()
  -> si hay DataIntegrityViolationException
  -> retryLink()
```

### Fase 4 — API y errores

Crear:

```text
GET    /api/consent/providers
POST   /api/consent/providers/{id}/link
DELETE /api/consent/providers/{id}
```

Agregar:

- DTO de respuesta;
- mapper de estados internos a estados públicos;
- `ProblemDetail`;
- `ProviderNotFoundException` → 400;
- `LinkNotFoundException` → 404;
- `@ControllerAdvice`.

Los controllers deben extraer exclusivamente:

```java
jwt.getSubject()
```

### Fase 5 — Gateway

Cambiar la ruta actual:

```yaml
Path=/api/consents/**,/api/accounts/**
```

por:

```yaml
Path=/api/consent/providers/**
```

Eliminar los predicates obsoletos `/api/consents/**` y `/api/accounts/**`.

### Fase 6 — Pruebas backend

Implementar pruebas de integración contra PostgreSQL real para:

- listado de los tres proveedores;
- usuario sin vínculos;
- vínculo nuevo;
- vínculo idempotente;
- revocación;
- revocación repetida;
- revinculación;
- proveedor inexistente;
- ownership entre dos usuarios;
- `401`;
- persistencia tras reiniciar contexto;
- índice único parcial;
- carrera de dos vinculaciones simultáneas.

No usar H2.

### Fase 7 — Conexión real del frontend

Reemplazar en `request-wallets.ts` el uso de `/api/demo/wallets` por llamadas separadas:

```text
GET    /api/bff/consent/providers
POST   /api/bff/consent/providers/{id}/link
DELETE /api/bff/consent/providers/{id}
```

La mutation actual mezcla operación y consulta en un único POST demo. La implementación real debe:

1. ejecutar link o revoke;
2. volver a ejecutar GET si responde correctamente;
3. actualizar el snapshot;
4. mostrar el toast correspondiente;
5. mapear `ProblemDetail` a un error visible.

Eliminar de la lógica real `scenario`, `fail`, `expanded`, `refreshed` y `demo-worker`, o mantenerlos únicamente detrás de una variable de entorno de demo.

### Fase 8 — Ajuste visual

Actualizar los tipos y componentes para soportar:

```ts
type WalletStatus = "linked" | "revoked" | "expired" | "not_linked";
```

Comportamiento recomendado:

- `linked`: muestra cuentas y acción revocar;
- `revoked`: muestra permiso retirado y acción reactivar;
- `expired`: muestra vencido y acción reactivar;
- `not_linked`: muestra proveedor disponible y acción vincular;
- `unavailable`: muestra error parcial sin ocultar los demás proveedores.

### Fase 9 — Compose mínimo y ejecución E2E

Agregar un entorno mínimo con:

```text
PostgreSQL
Keycloak
Consent Service
API Gateway
Web
```

Usar URLs estáticas:

```text
Gateway → http://consent-service:8082
BFF → http://localhost:8080
```

Mantener un issuer único:

```text
http://localhost:8180/realms/interwallets
```

Documentar variables, comandos de arranque, credenciales de prueba, reinicio de la base, callback y prueba con dos usuarios.

## Orden concreto de ejecución

1. Cerrar `sauce`, `unavailable` y `expired`.
2. Implementar V2 y corregir `user_sub`.
3. Implementar catálogo.
4. Implementar service y repositorios.
5. Implementar controller, DTOs y `ProblemDetail`.
6. Corregir routing del Gateway.
7. Ejecutar pruebas backend.
8. Adaptar tipos y componentes de la UI.
9. Reemplazar el request demo por BFF real.
10. Crear Compose mínimo.
11. Validar flujo E2E con dos usuarios.
12. Actualizar `integracion-2.md` y README.

## Criterio de cierre

La integración estará terminada cuando:

- un usuario vincule `sauce`;
- PostgreSQL conserve la vinculación;
- al recargar aparezca como `linked`;
- pueda revocarla y aparezca como `revoked`;
- pueda revincularla;
- otro usuario no pueda verla ni revocarla;
- el flujo pase realmente por Keycloak → BFF → Gateway → Consent Service;
- los tests backend pasen contra PostgreSQL real.

## Estado inicial

Este documento no modifica el prompt original ni implementa código. El siguiente paso recomendado es completar la Fase 0 y congelar el contrato antes de tocar la migración.
