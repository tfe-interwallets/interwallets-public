# consent-service v1 frente a la especificación
**Version 1.5.0** · InterWallets · 2026-12-13

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` como el resultado del cruce. Leé `[BUG]` como brechas o defectos que conviene resolver. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como decisión pendiente del equipo. Se compara la versión staged de consent-service (2026-12-11) con la [especificación](../../specification/README.md) extraída del informe «Entrega 3». No se ejecutaron los tests.

---

## 1. Qué se revisó

**[NOTE]**
- Código staged de `apps/backend/consent-service` (API, aplicación, dominio, catálogo, persistencia, `V2__consent_core.sql`, `application.yml`) y sus tests.
- Cambio de rutas en `api-gateway/src/main/resources/application.yml`.
- Contexto no staged pero relevante: `SecurityConfig` de consent y del gateway, `V1__*.sql`, `ProviderCredential`, consumidor `user.events`, realm de Keycloak.

## 2. Resumen

**[SPEC]**
- **Bien resuelto:** aislamiento por `sub` (RF-03/RNF-02), vinculación idempotente (RF-04), consentimiento con vigencia y vencimiento efectivo (RF-05/T-18), revocación idempotente (RF-06), listado con estado (RF-07), renovación sin desvincular (RF-48), separación lectura/operación por rol y por alcance del consentimiento (RF-49), control de concurrencia (índice único parcial + `@Version`), errores RFC 9457, cuentas enmascaradas (RNF-41). El mock queda detrás de un flag, sin borrarlo.
- **Brechas principales:** sin verificación reforzada (RNF-36), sin auditoría de consentimientos (RNF-08/T-06), la vinculación no pasa por el proveedor (CU-02, RF-40, RNF-38), todos los usuarios reciben las mismas cuentas (riesgo para RF-03 y OE5 aguas abajo), el scope `transfers:write` lo reciben todos los tokens, y el consumidor `UserDeleted` quedó con un tipo de id incompatible con el nuevo modelo.
- **Desvíos de diseño respecto del informe** (el código es razonable; hay que actualizar el informe): rutas `/api/consent/**`, estado `LINKED` en lugar de `ACTIVE`, `user_sub` texto en lugar de `user_id` UUID, TRANSFER implica READ, vigencia de 90 días.

## 3. Cobertura requisito por requisito

**[SPEC]**
Valores: ✅ cumple el criterio de aceptación · 🟡 parcial · ❌ no cubierto · — no aplica a consent.

| Req. | Criterio de aceptación (resumen) | Estado | Evidencia en código / test | Observación |
| --- | --- | --- | --- | --- |
| RF-01 / RNF-01 | Sin credenciales válidas → rechazo | ✅ | `SecurityConfig` (todo autenticado salvo health/info); test `rejectsRequestsWithoutJwt` | |
| RF-03 / RNF-02 | Recursos ajenos denegados | ✅ | Todas las consultas filtran por `userSub` del JWT; 404 sin revelar existencia; test `aUserNeverSeesOrChangesAnotherUsersLink` | Correcto también en `/internal/consent/accounts` |
| RF-04 | Tras vincular, las cuentas del proveedor quedan asociadas al usuario | 🟡 | `ProviderLinkService.link` + `ProviderAccountsPort`; test `linkAssociatesMaskedAccountsAndIsIdempotent` | Las cuentas salen de un catálogo local igual para todos los usuarios (ver B-04). No hay interacción con el proveedor |
| RF-05 / RNF-03 | Sin consentimiento vigente no se consulta ni se opera | 🟡 | `Consent.isActiveAt`, filtro en `activeAccounts`; test `anExpiredConsentBlocksTheAccountsUntilItIsRenewed` | Específico (proveedor + alcance) y con vigencia: sí. «Informado»: no se registra qué se aceptó (texto o versión, finalidad) (ver B-07). El bloqueo efectivo depende de que query y transfer usen `/internal/consent/accounts` |
| RF-06 | Tras revocar se bloquean consultas y operaciones | ✅ código · 🟡 test | `revoke` revoca vínculo y consentimientos; `activeAccounts` solo toma `LINKED` | El test de revocación no comprueba que `/internal/consent/accounts` quede vacío después de revocar (ver B-09) |
| RF-07 | Lista que distingue activas, revocadas y proveedores no disponibles | 🟡 | `GET /api/consent/providers` con `not_linked`/`linked`/`expired`/`revoked` | `unavailable` siempre vacío: la «disponibilidad» del proveedor todavía no se informa (aceptable mientras el catálogo sea local) |
| RF-08 / RF-50 | Usuarios preconfigurados en el IAM | — | Keycloak | Sin cambios en consent |
| RF-48 | Renovar vencido o próximo a vencer sin desvincular | ✅ | `renew` (EXPIRED o LINKED); 409 si está revocado; test de vencimiento y renovación | «Próximo a vencer»: se expone `expiresAt`; el aviso queda del lado de la web |
| RF-49 / T-04 | Solo consulta → no puede iniciar transferencia | 🟡 | Cambios exigen rol `wallet-user`; TRANSFER exige `SCOPE_transfers:write`; `/internal…?scope=TRANSFER`; tests `changesNeedTheWalletUserRole`, `transferScopeNeedsTransfersWriteAndImpliesRead` | `transfers:write` es scope por defecto del cliente en el realm: todo token lo trae, así que en la práctica la separación descansa solo en el rol (ver B-05). La aplicación real del alcance TRANSFER depende de transfer-service |
| RNF-36 / T-01 / T-08 | Vincular exige verificación reforzada reciente | ❌ | No se valida `acr` ni `auth_time` | Pendiente reconocido en el README |
| RNF-37 / T-02 / T-19 | Firma, emisor, audiencia y vencimiento | ✅ | `JwtValidators.createDefaultWithIssuer` + `AudienceValidator` | No hay test de token vencido o manipulado en consent (sí aceptación y rechazo sin JWT) |
| RNF-38 / T-07 | Tokens del proveedor cifrados en reposo | ❌ (sin uso) | `provider_credential` existe pero no se escribe | Coherente con la ausencia de flujo con el proveedor |
| RNF-40 / T-11 | Entradas validadas | ✅ | `providerId` contra el catálogo; `scope` con `parse` → 400 | |
| RNF-41 / T-05 | Identificadores enmascarados | ✅ | API pública expone `id` interno + `maskedRef` (`****0001`); `externalAccountId` solo en `/internal` | Revisar que los logs tampoco lo impriman cuando se agreguen |
| RNF-08 / T-06 | Se registran consentimientos con identidad, momento y resultado | ❌ | Solo columnas `linked_at`, `revoked_at`, `updated_at` | No hay evento de auditoría ni outbox (ver B-02) |
| RNF-42 | Registros sin secretos e inmutables | — | | Depende de audit-service |
| RF-46 | Correlación | 🟡 | Heredado de Micrometer, si está configurado | Nada específico en este cambio |
| RNF-12 | Estado consistente ante interrupciones | ✅ | Transacciones explícitas; índice único parcial; reintento ante carrera | |
| RNF-29 | Pruebas automatizadas con datos conocidos | 🟡 | 10 tests de API con Testcontainers + tests de dominio y catálogo | `@Testcontainers(disabledWithoutDocker = true)`: sin Docker los tests de API se **saltan** sin fallar (ver B-10) |
| RNF-34 | Formatos consistentes | ✅ | UUID, `timestamptz`, ISO 4217 de 3 letras, ISO-8601 para la vigencia | |
| RF-41 / RNF-46 | Eventos | ❌ | Consumidor `userDeleted` es un stub | Ver B-06 |

## 4. Modelo de datos frente al informe (4.2.3 y Figura 6)

**[SPEC]**
| Elemento | Informe | Código v1 | Valoración |
| --- | --- | --- | --- |
| Identidad | `provider_link.user_id` UUID | `user_sub varchar(255)` | Mejor: el `sub` de Keycloak no tiene por qué ser un UUID. Actualizar el informe |
| Estados del vínculo | `ACTIVE`, `REVOKED`, `EXPIRED` | `LINKED`, `REVOKED`, `EXPIRED` + `NOT_LINKED` (solo vista) | Renombrado. Actualizar el informe y la Figura 6 |
| Invariante `revoked_at` | — | CHECK `(status = 'REVOKED') = (revoked_at IS NOT NULL)` | Añadido valioso |
| Vínculo vigente único | — | Índice único parcial `(user_sub, provider_code) WHERE status <> 'REVOKED'` | Añadido; resuelve concurrencia |
| Concurrencia | Bloqueo optimista solo en `transfer_order` | También `@Version` en `provider_link` + `updated_at` | Añadido |
| Consentimiento | READ o TRANSFER con vigencia y revocación | Igual; historial de consentimientos por vínculo; TRANSFER cubre READ | La implicación TRANSFER ⊇ READ es una decisión nueva: registrarla |
| Vigencia | [?] pendiente | `CONSENT_TTL=P90D` (provisional) | Cierra D-01 en el código; falta en el informe |
| `linked_account` | id externo único por vínculo, ISO 4217, ref. enmascarada | Igual; se toma una foto al vincular | Las cuentas no se refrescan al renovar ni después |
| `provider_credential` | Credencial cifrable | Tabla sin uso | Pendiente |
| FK | Sin FK entre servicios | FK solo internas (`consent`, `linked_account` → `provider_link`) | Correcto |

## 5. API frente al informe (4.2.1)

**[SPEC]**
| Informe | Código v1 | Valoración |
| --- | --- | --- |
| Gateway enruta `/api/consents/**` y `/api/accounts/**` a consent | `/api/consent/**` (persistente) + `/api/consents/**` (mock); `/api/accounts/**` comentado | Desvío justificado. Actualizar 4.2.1 (B-16 de [09-open-issues](../../specification/09-open-issues.md)) |
| `/internal/**` denegado en el gateway | Se mantiene (`denyAll` en `SecurityConfig` del gateway) | ✅ RNF-43 |
| Errores normalizados | `ProblemDetail` con `type` `urn:interwallets:consent:*` | ✅ Buen candidato para estandarizar en todos los servicios |
| Lectura con scope `accounts:read` | `GET /providers` y `/internal/consent/accounts` | ✅ |

## 6. Brechas y defectos

**[BUG]**
| # | Severidad | Brecha | Requisitos | Sugerencia (sin aplicar) |
| --- | --- | --- | --- | --- |
| B-01 | Alta | Vincular no exige verificación reforzada | RNF-36, T-08 | Diferido a un ticket separado (2026-12-11): step-up con niveles de autenticación (ACR/LoA) y TOTP en Keycloak, flujo nuevo sin tocar el browser flow actual, check en consent detrás de un switch apagado por defecto |
| B-02 | Alta | Vincular, revocar, renovar y vencer no dejan registro de auditoría | RNF-08, T-06, RF-46 | Mitigado en forma provisional: log estructurado `interwallets.audit.consent` con marcadores `[AUDITORIA-PENDIENTE]` en cada acción. Pendiente: evento de outbox en la misma transacción, consumido por audit-service |
| B-03 | Media | La vinculación no involucra al proveedor (sin autorización ni credencial) | CU-02, RF-40, RNF-38 | Asumido para v1 detrás de `ProviderAccountsPort`; definir el flujo cuando integration-service exponga endpoints |
| B-04 | Media | Todos los usuarios reciben las mismas cuentas externas (`A-0001`…) | RF-04, RF-03, OE5 | Con dos usuarios, ambos tendrán la misma cuenta del proveedor: transfer y query no podrán demostrar aislamiento real. Mapear `sub` → titular del simulador (`customer-1`…) antes del incremento de transferencias |
| B-05 | Media | `transfers:write` es scope por defecto del cliente: cualquier token lo trae | RF-49, T-04 | Pasarlo a `optionalClientScopes` o mapearlo por rol; agregar a Keycloak un usuario solo `wallet-viewer` para las pruebas de acceso (hoy `wallet.user` tiene los dos roles) |
| B-06 | Media | `UserDeletedEvent.userId` es `UUID`, pero la identidad ahora es `user_sub` texto | RF-41, RNF-07 | Cambiar el evento a `String sub` antes de implementar el consumidor |
| B-07 | Baja | No se guarda evidencia de consentimiento «informado» (texto o versión, finalidad) | RNF-03, RNF-07 | Agregar a `consent` una referencia a la versión del texto aceptado |
| B-08 | Baja | El vencimiento se persiste de forma diferida (solo al listar o al consultar el estado); un `GET` escribe en la base | T-18 | Funcionalmente correcto (`/internal` filtra por fecha). Si la auditoría necesita el momento exacto del vencimiento, usar un proceso periódico o derivar el estado al leer |
| B-09 | Baja | Ningún test comprueba que revocar vacía `/internal/consent/accounts` | RF-06 | Agregar la aserción al test de revocación |
| B-10 | Baja | Los tests de API se saltan sin Docker | RNF-29, RNF-45 | En CI, exigir Docker o fallar si se saltan, para que la compuerta tenga evidencia real |
| B-11 | Baja | Sin pruebas de token vencido, manipulado o con otra audiencia en consent | RNF-37, T-02 | Agregarlas con `TestJwt` |
| B-12 | Info | No se puede bajar de TRANSFER a READ sin revocar | RF-49, RNF-03 | [?] Decidir si «específico» exige permitir reducir el alcance |
| B-13 | Info | `/internal/consent/accounts?scope=TRANSFER` exige solo `accounts:read` | RF-49 | Aceptable (es interno y filtra por `sub`); opcionalmente exigir `transfers:write` |
| B-14 | Info | El mock sigue activo por defecto y la web todavía lo usa | RF-04 | Esperado durante la migración del front |
| B-15 | Alta | **El mock y la API persistente ya no coinciden**: migrar la web no es solo cambiar la URL. Proveedores distintos (`sauce`/`junco`/`ceibo` frente a `sim-a`/`sim-b`/`sim-c`); el mock permite `reactivate` de un vínculo revocado, pero en el modelo real uno revocado es historial y se vuelve a vincular; el mock no tiene estado `expired` ni alcance `READ`/`TRANSFER` | RF-04, RF-06, RF-48, RF-49 | Al migrar la web: adaptar ids de proveedor, cambiar «reactivar» por «vincular de nuevo» y agregar en la UI el vencido con «renovar» y la elección de alcance |

## 7. Estado de las brechas

**[SPEC]**
Actualizado el 2026-12-11. Ejecutados con Docker 29.4.3 y PostgreSQL 17 en Testcontainers: 30 tests, 0 saltados, 0 fallos (`ConsentProviderApiTests` 12, `ConsentServiceApplicationTests` 5, `ProviderLinkLifecycleTests` 5, `MockWalletStoreTests` 4, `ProviderCatalogTests` 3, `ConsentErrorCodeTests` 1).

Revisado de nuevo el 2026-12-11 después de los refactors de la [propuesta de arquitectura](consent-service-architecture-proposal.md) (subpaquetes, jerarquía de excepciones, repositorios en `domain`): no cambian comportamiento ni contrato, así que ninguna brecha cambió de estado. La mejora es de calidad de código y se sigue en la tabla de malas prácticas de esa propuesta.

La unificación de la seguridad en el módulo `common-security` (A-15, P6 punto 18) va en un **PR separado**, porque cambia los seis servicios y no solo consent-service. No cambia el estado de ninguna brecha: B-11 sigue resuelta con las mismas reglas de validación. Ver [plan-a15-common-security](plan-a15-common-security.md).

**Etapa 3 (2026-12-13):** el contrato que consume la web se conserva. `POST /api/consent/providers/{id}/link` responde `201` + `Location` cuando crea el vínculo (la web lo ignora y sigue leyendo el cuerpo); `status` y `scope` pasan a enums con `@JsonValue`, que serializan los mismos strings. B-15 (divergencia mock/API) sigue pendiente; B-14 tampoco cambia.

**Resueltas**

| # | Qué se hizo |
| --- | --- |
| B-06 | `UserDeletedEvent(String sub, Instant occurredAt)`: misma identidad que `provider_link.user_sub` |
| B-09 | El test de revocación comprueba que `/internal/consent/accounts` queda vacío (READ y TRANSFER) |
| B-11 | Test `rejectsExpiredForeignOrForgedTokens`: token vencido, otra audiencia, otro emisor, firmado con otra clave y payload alterado → 401, sin crear vínculos. El decoder de tests ahora usa el mismo validador que producción (`SecurityConfig.tokenValidator`; en el PR separado de `common-security` pasa a `JwtValidation.validator`); antes no validaba la audiencia |
| B-10 | CI verifica Docker antes de correr los tests y falla si algún XML de resultados tiene tests saltados (`.github/workflows/ci.yml`), así que un verde ya no puede significar «todo saltado» |

**Mitigadas en forma provisional**

| # | Estado |
| --- | --- |
| B-02 | Log estructurado `interwallets.audit.consent` con marcadores `[AUDITORIA-PENDIENTE]`. Pendiente: outbox consumido por audit-service, y registrar también las denegaciones 403/404 |

**Pendientes**

| # | Pendiente | Dónde se resuelve |
| --- | --- | --- |
| B-01 | Verificación reforzada (step-up ACR/LoA + TOTP) | Ticket separado de Keycloak |
| B-03 | Vincular a través del proveedor: autorización y credencial cifrada (RNF-38) | Cuando integration-service exponga endpoints |
| B-04 | Cuentas por usuario: mapear `sub` → titular del simulador | Antes del incremento de transferencias; depende de integration-service |
| B-05 | Sacar `transfers:write` de los scopes por defecto; agregar un usuario solo `wallet-viewer` | Ticket de Keycloak, junto con B-01 |
| B-07 | Evidencia de consentimiento «informado» (RNF-03): guardar qué versión del texto aceptó el usuario. Se implementó y se retiró el 2026-12-11 por decisión del equipo; queda como pendiente | Cuando se decida cómo mostrar y versionar el texto en la web |
| B-08 | Vencimiento persistido de forma diferida | Solo si la auditoría necesita el instante exacto |
| B-12 | [?] Permitir bajar de TRANSFER a READ sin revocar | Decisión del equipo. En la etapa 3 se mantiene el comportamiento actual y se documenta: revocar y volver a vincular con `READ` |
| B-13 | `/internal/consent/accounts?scope=TRANSFER` solo exige `accounts:read` | Opcional |
| B-14 | El mock sigue activo por defecto | Cuando la web migre a `/api/consent/providers` |
| B-15 | **Importante.** Mock y API persistente divergen (ids de proveedor, `reactivate`, sin `expired` ni alcance): la migración de la web incluye cambios de UI | Antes de migrar la web; junto con B-14 |
| — | `ConsentServiceApplicationTests` tiene su propio decoder, que no valida la audiencia | Opcional: pasarlo a `TestJwt.decoder()` |
| — | El consumidor `UserDeleted` sigue siendo un stub que solo loguea | Cuando se activen los eventos (RF-41) |

## 8. Qué actualizar en el informe

**[NOTE]**
Ver [report-updates](../../specification/report-updates.md), que reúne estos cambios y los demás desvíos.
- 4.2.1: rutas `/api/consent/**` y `/internal/consent/accounts`; `/api/accounts/**` desaparece.
- 4.2.3 y Figura 6: `user_sub` texto, estado `LINKED`, `updated_at`, `version`, índice único parcial, invariante de `revoked_at`.
- Tablas 9 y 23: estado «implementado» para RF-03 a RF-07, RF-48 y RF-49; vigencia de 90 días (provisional).
- Registrar como decisión: TRANSFER implica READ; un vínculo revocado es historial y volver a vincular crea uno nuevo; vencimiento aplicado al consultar.

## 9. Historial de cambios

**[NOTE]**
- 1.5.0 · Etapa 3: B-10 resuelta en CI; B-12 documentada (se mantiene el comportamiento); contrato de la web conservado con `201`+`Location` y enums.
- 1.4.0 · `common-security` (A-15) se integra en un PR separado; documento movido a `consent-ms-build1/`.
- 1.3.0 · Conteo de tests actualizado a 30; nota de que los refactors no cambian el estado de las brechas.
- 1.2.0 · B-15: divergencia entre el mock y la API persistente, a resolver al migrar la web.
- 1.1.0 · B-06, B-09 y B-11 resueltos; B-02 mitigado; B-07 retirado y resto listado como pendiente en §7.
- 1.0.0 · Cruce de la primera versión persistente de consent-service con la especificación.
