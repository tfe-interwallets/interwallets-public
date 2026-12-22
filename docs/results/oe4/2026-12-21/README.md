# OE4 · Verificación local de auditoría, protección de datos y transferencias
**Version 1.5.0** · InterWallets · 21/12/2026 (Argentina)

---

## AI READING INSTRUCTION

Leé `[SPEC]` para identificar versiones, resultados y alcance. `[NOTE]` aporta contexto y `[?]` indica qué queda por demostrar.

---

**[NOTE]**
Las secciones 7 a 10 conservan el estado del 21/12. La sección 9 es la línea de base previa a la protección de referencias. La sección 10 actualiza RNF-38. La [verificación del 22/12](../2026-12-22/README.md) actualiza RNF-04.

## 1. Versiones y resultados

**[SPEC]**
| Base y cambios aplicados | Gateway | Auditoría | Consentimientos | Transferencias | Total |
|---|---:|---:|---:|---:|---:|
| `3262d23` con los PR [#50](https://github.com/tfe-interwallets/interwallets/pull/50) (`2c3eee6`) y [#58](https://github.com/tfe-interwallets/interwallets/pull/58) (`6886ea5`) aplicados localmente | 8 | 15 | 49 | 127 | 199 |
| `3262d23` y las tres regresiones de esta rama, solo clases seleccionadas | — | 2 | — | 38 | 40 |
| Ambos PR y las regresiones, módulo de auditoría y dos clases de transferencias | — | 16 | — | 38 | 54 |

**[NOTE]**
- Cero fallos, errores y omisiones en las series indicadas. Las selecciones se solapan. No sumarlas ni utilizarlas para justificar las 501 pruebas históricas del artículo.
- Las ejecuciones se hicieron con Java 25, Gradle Wrapper, Docker Desktop y PostgreSQL de Testcontainers. Los informes de las dos selecciones se resumen en [verification.csv](verification.csv) sin volcar registros de aplicación.
- El primer ensayo comprueba la convivencia de los dos PR sobre la base indicada. No implica que se hayan integrado en `main` ni que se haya ejecutado el análisis dinámico o la web.

## 2. Qué explica el 503 de cuentas

**[SPEC]**
| Condición | Resultado observado | Prueba |
|---|---|---|
| Modo simulado, sin sesión | 401 | `TransferServiceApplicationTests.transferCatalogRequiresPersistentModeEvenForAnAuthorizedUser` |
| Modo simulado, usuario autorizado | 503 | Misma prueba con HTTP y el contexto de Spring |
| Catálogo persistente, dependencia de consentimientos simulada en 503 | 503 | `TransferClientTests.persistentCatalogRecoversAfterConsentOutageAndOnlyReturnsMaskedAccounts` |
| Misma prueba, dependencia recuperada | 200, referencia enmascarada y sin campo `externalAccountId` | Segunda consulta con MockMvc y cliente HTTP simulado |

**[NOTE]**
[El script DAST](../../../../deploy/scripts/dast.sh) carga Compose base, local y la configuración de DAST. El modo simulado está activo por defecto y la activación de la integración se encuentra en [otro archivo](../../../../deploy/compose.transfer.yml).

El controlador de `GET /api/transfers/accounts` devuelve 503 cuando falta el componente persistente. La prueba en modo simulado reproduce esa ruta sin necesidad de una caída externa.

**[?]**
La causa de la respuesta histórica requiere la configuración efectiva y los registros de aquella ejecución. Separar los modos en el informe de ZAP y comprobar el circuito completo A/B con los servicios integrados antes de declarar resuelta la observación. No se reprodujo un 500 en estos casos.

## 3. Auditoría y PR revisados

**[SPEC]**
- `TransferAuditTests.discardsAnUnknownSourceBeforeAnyLegitimateDelivery` comprueba que una fuente distinta no crea una fila. Con los mismos identificadores y la fuente esperada se inserta una fila. El control valida el campo declarado, sin demostrar por sí solo la identidad del productor de Kafka (T-12).
- La consulta de deduplicación ahora se limita a la orden de cada prueba. Evita contar eventos generados por otras pruebas en la misma base.
- El PR #50 añade persistencia y enmascaramiento al consumidor genérico. Requiere `APP_AUDIT_EVENTS_ENABLED=true` y seleccionar `auditEvents` en `KAFKA_FUNCTIONS`. El perfil integrado revisado selecciona solo `transferEvents`. Confirmar también un productor para cada acción esperada.
- El PR #58 restringe el detalle de Actuator y configura `poweredByHeader: false`. Verificar las cabeceras de la web desplegada en el laboratorio y conservar la reevaluación de cada alerta antes de cerrar T-17.

**[?]**
La atribución mediante la orden se verificó en la sección 6.3. Queda por acreditar la conservación y consulta autorizada durante el período de retención del sistema.

## 4. Matriz preliminar de controles seleccionados

**[SPEC]**
La selección usa [OWASP ASVS 5.0.0, capítulo V16](https://github.com/OWASP/ASVS/blob/v5.0.0/5.0/en/0x25-V16-Security-Logging-and-Error-Handling.md). Son controles de nivel 2 relacionados con esta revisión. No constituye una declaración de conformidad con el nivel completo.

| ASVS | Evidencia disponible | Estado y comprobación pendiente |
|---|---|---|
| 16.1.1 | Se identificaron la tabla `audit_event` y registros `consent_audit` | Parcial. Completar destinos por servicio, retención, formato y permisos de acceso. |
| 16.2.1 | Seis órdenes atribuidas al sujeto y 18 eventos correlacionados | Parcial. Faltan accesos y consistencia transaccional en consentimientos. |
| 16.2.5 | Pruebas de enmascaramiento del PR #50 y catálogo de cuentas | Parcial. La respuesta HTTP no acredita el contenido de los logs. Verificar los registros de cada flujo con datos sintéticos. |
| 16.3.1 y 16.3.2 | Las pruebas de acceso distinguen peticiones autorizadas y rechazadas | Pendiente. Recuperar registros de autenticaciones válidas y fallidas y denegaciones de autorización. |
| 16.4.2 | El rol de aplicación en PostgreSQL permite inserción y deniega modificación y borrado | Parcial. Verificar lectura autorizada y protección de los demás destinos de registro. |
| 16.5.2 | El catálogo responde 503 y vuelve a 200 al recuperarse la dependencia simulada | Parcial. Completar la prueba integrada con gateway, verificar el mensaje al usuario y descartar operaciones no deseadas. |

## 5. Reproducción

**[SPEC]**
Desde la raíz del repositorio, con Docker disponible, ejecutar las regresiones sobre esta rama. Para repetir la tercera fila, aplicar además las dos revisiones indicadas en un árbol de trabajo de prueba y quitar el filtro de auditoría.

```powershell
.\gradlew.bat :backend:transfer-service:test --tests '*TransferClientTests' --tests '*TransferServiceApplicationTests' :backend:audit-service:test --tests '*TransferAuditTests'
```

Para la primera fila, preparar una copia aislada de `3262d23` solo con los dos PR y ejecutar los cuatro módulos.

```powershell
.\gradlew.bat :backend:audit-service:test :backend:api-gateway:test :backend:transfer-service:test :backend:consent-service:test --continue
```

Los informes XML quedan en `apps/backend/<módulo>/build/test-results/test/`. Conservar los recuentos de cada ejecución antes de iniciar la siguiente.

## 6. Auditoría y protección de datos en el perfil integrado

**[SPEC]**
Se utilizó la aplicación de `3262d23` con cambios locales de pruebas, sin los PR #50 y #58. Los datos son sintéticos. El apartado 3.2 y los RNF de la versión 19.0 del TFM definen los criterios de cierre.

### 6.1 Consentimientos y accesos

**[BUG] RNF-08 · Una operación revertida deja un éxito en el registro**
- **Síntoma.** Al revertir una vinculación se observaron cero vínculos persistidos y una línea `outcome=created`. El resultado del diagnóstico fue `OE4 rollback links=0 creationLogged=true`.
- **Causa.** [ProviderLinkService](../../../../apps/backend/consent-service/src/main/java/com/interwallets/consent/application/ProviderLinkService.java) escribe en el registro antes de confirmar la transacción. La línea sobrevive a la reversión.
- **Corrección propuesta.** Guardar el evento de éxito en la misma transacción que el consentimiento. Permitir su consulta restringida o entregarlo de forma idempotente a auditoría. Registrar por separado las denegaciones y fallos. Comprobar que una reversión nunca deje un éxito y que el reintento produzca un único resultado confirmado.

**[NOTE]**
La prueba permanente `consentAuditIdentifiesTheActorAndOutcomeWithoutAccountNumbersOrBearerToken` comprobó alta, renovación y revocación por HTTP. Verificó el sujeto, proveedor, alcance y resultado, sin encontrar el JWT sintético ni las dos referencias completas de Sim-A en la salida capturada.

Para reproducir el diagnóstico temporal, añadir este método a [ConsentProviderApiTests](../../../../apps/backend/consent-service/src/test/java/com/interwallets/consent/ConsentProviderApiTests.java) en una copia de prueba. La observación del defecto no forma parte del recuento final de regresión.

```java
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void observeRollback(CapturedOutput output,
            @Autowired com.interwallets.consent.application.ProviderLinkService service,
            @Autowired org.springframework.transaction.PlatformTransactionManager manager) {
        String sub = newSub();
        new org.springframework.transaction.support.TransactionTemplate(manager).executeWithoutResult(status -> {
            service.link(sub, "sim-a", com.interwallets.consent.domain.consent.ConsentScope.READ);
            status.setRollbackOnly();
        });
        assertTrue(links.findByUserSubOrderByLinkedAtDesc(sub).isEmpty());
        boolean creationLogged = output.getAll().contains(
                "consent_audit action=link sub=" + sub + " provider=sim-a scope=READ outcome=created");
        System.out.println("OE4 rollback links=0 creationLogged=" + creationLogged);
    }
```

**[SPEC]**
- En el realm local `interwallets`, PostgreSQL informó `events_enabled=false` y `admin_events_enabled=false`. El primero afecta a la conservación de los accesos en Keycloak. El segundo es un dato de configuración adicional, sin convertir la administración de usuarios en requisito del prototipo.
- Para RNF-08, habilitar un destino consultable para accesos correctos y denegados, registrar las denegaciones de autorización del sistema y comprobar identidad cuando se conozca, instante, acción y resultado. Definir quién puede leer los registros y cuánto se conservan. La rotación de salida de contenedores no demuestra por sí sola esta cobertura.
- Se consultaron los permisos efectivos sobre `audit_event`. El rol `audit_app` puede leer e insertar. No puede modificar, eliminar ni truncar. Esta restricción se verificó en la base de auditoría del laboratorio y no se extiende automáticamente a los demás destinos.

### 6.2 Datos en tránsito y en reposo

**[SPEC]**
- **RNF-04.** [Compose](../../../../deploy/compose.yml) usa HTTP entre web y gateway y hacia los simuladores. El [perfil integrado](../../../../deploy/compose.transfer.yml) usa HTTP hacia consentimientos e integración y `SASL_PLAINTEXT` para Kafka. Las ACL del broker limitan productores y consumidores. Para acreditar la protección en tránsito, proteger los canales con TLS o un transporte equivalente y verificar su configuración efectiva. El TFM no impone mTLS como única alternativa.
- **RNF-38.** El modelo de consentimientos distingue `external_account_id` de `masked_ref`. El primero se usa internamente, el segundo se expone al usuario. El enmascaramiento público no acredita cifrado de la columna ni del volumen.
- **RNF-41 y RNF-42.** Limitar la lectura de las referencias completas a procesos autorizados y demostrar el tratamiento de los datos clasificados como sensibles. No extrapolar la revisión de mensajes concretos a todas las trazas, copias, respuestas internas o errores del sistema.

### 6.3 Resultado integrado y límites

**[SPEC]**
- Pasaron las [50 pruebas de consentimientos](consent.csv), sin fallos, errores ni omisiones. La comprobación temporal de reversión se ejecutó aparte.
- El [verificador](../../../../scripts/transfer/verify.ps1) ejecutó el recorrido web con Keycloak, dos proveedores, PostgreSQL y Kafka. Se completaron seis transferencias de un mismo usuario con seis correlaciones distintas. Se verificaron débito, crédito y tres eventos por orden, con las acciones y resultados esperados. Los identificadores del outbox coincidieron con los de auditoría.
- En la consulta final, los 18 eventos tenían `user_id` nulo. Se reconstruyó la identidad por `audit_event.resource_ref = transfer_order.id` y `audit_event.trace_id = transfer_order.correlation_id`, verificando `transfer_order.user_sub` contra el sujeto sintético de la sesión. La atribución depende de conservar la orden y poder consultarla con permisos adecuados.
- El catálogo integrado respondió 200. El ensayo no reprodujo el 500 ni el 503 del informe histórico en este recorrido válido.
- Keycloak registró cero filas `LOGIN` del usuario en `event_entity` pese al inicio de sesión correcto. Se observaron tres líneas de vinculación del usuario principal con dos proveedores. La tabla `provider_credential` quedó vacía. Esto no acredita el cifrado de tokens.
- El verificador buscó tres referencias sintéticas en la tabla y encontró las tres. Una consulta complementaria con las referencias de los participantes del ensayo identificó las siete filas de `linked_account` por su valor completo. Ninguno de esos valores coincidió con `masked_ref`. Hay datos legibles para el rol de inspección SQL. No se inspeccionó el cifrado del disco.
- La comprobación automatizada no encontró los marcadores de cuenta y token seleccionados en siete servicios. Una muestra adicional de los ocho servicios, incluido Keycloak, tras completarse las órdenes, no encontró las referencias sintéticas ampliadas ni el patrón de JWT. La entrega a auditoría aún estaba en curso en esa muestra. La comprobación final del verificador se hizo después de la entrega.

**[NOTE]**
Reproducción desde la raíz en PowerShell con Docker, el Gradle Wrapper y el entorno de navegador del proyecto. La opción `-AuditEvidence` habilita controles adicionales y solo imprime recuentos para los indicadores nuevos.

```powershell
.\gradlew.bat :backend:consent-service:test
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence
```

La salida de la ejecución fue `OE4 orders=6 loginRows=0 linkedProviders=2 consentLogs=3 credentialRows=0 plaintextSampleRefs=3 logMarkers=0`. Los recuentos de accesos, referencias y credenciales son observaciones. La salida exitosa del script no certifica esos controles.

Consultas complementarias en las bases locales correspondientes, antes de retirar el proyecto temporal. La columna de referencias se compara exclusivamente con datos sintéticos.

```sql
-- interwallets_keycloak
SELECT events_enabled, admin_events_enabled FROM realm WHERE name = 'interwallets';
-- interwallets_audit
SELECT count(*), count(user_id), count(DISTINCT resource_ref) FROM audit_event;
SELECT perm, has_table_privilege('audit_app', 'audit_event', perm)
FROM unnest(ARRAY['SELECT','INSERT','UPDATE','DELETE','TRUNCATE']) AS p(perm);
-- interwallets_transfer
SELECT count(*), count(DISTINCT user_sub), count(DISTINCT correlation_id) FROM transfer_order;
-- interwallets_consent
SELECT count(*), count(*) FILTER (WHERE external_account_id IN
 ('A-0001','A-0002','A-0003','B10001','B10002','B10003','A-1001','A-2001','B11001','B12001')),
 count(*) FILTER (WHERE external_account_id = masked_ref)
FROM linked_account;
```

### 6.4 Dictamen de cierre de OE4

**[?]**
| Prioridad | Pendiente | Evidencia de cierre propuesta |
|---|---|---|
| 1 · RNF-08 y RNF-42 | Corregir la consistencia y conservación de la auditoría de consentimientos. | Alta, renovación, revocación, caducidad, denegación y reversión. Sin éxitos falsos y sin modificación de eventos anteriores por el servicio. |
| 2 · RNF-08 | Registrar autenticaciones y denegaciones en un destino protegido. | Recuperar un acceso válido, uno fallido y una denegación con resultado y momento, sin registrar credenciales. Comprobar retención y restricciones de lectura. |
| 3 · RNF-04 y RNF-38 | Proteger canales internos y clasificar referencias, claves y tokens. | Verificar transporte protegido y permisos efectivos. Si la referencia externa es sensible, acreditar cifrado en reposo y acceso mínimo o corregir el almacenamiento. Declarar cualquier cobertura parcial. |
| 4 · T-06 y T-12 | Mantener la atribución de órdenes y verificar autorizaciones del broker. | Documentar consulta por orden y correlación, retención y roles. Acreditar permisos de los productores independientemente del campo `source`. |
| 5 · OE4 completo | Completar el contraste con el modelo de amenazas y la reevaluación de controles. | Vincular la versión entregada a los informes de análisis estático, dependencias, acceso y DAST. Conservar hallazgos residuales y la selección ASVS acordada. |

**[NOTE]**
No se justifica duplicar el usuario en cada evento si la atribución por orden permanece autorizada y disponible. Una cadena de hashes, un panel de administración o una plataforma externa de registros son alternativas de diseño, no condiciones expresas de RNF-08.

## 7. Verificación después de implementar la auditoría

**[SPEC]**
Base `3262d23` y cambios locales de `codex/oe4-verification`, incluida la adaptación de #50 (`2c3eee6`). La aplicación ensayada no incluye #58. Consultar la [guía de operación y reproducción](../../../implementation/consent-access-audit.md).

| Control | Resultado local |
|---|---|
| Pruebas por módulo | [76 pruebas](implementation.csv), 51 de consentimientos, 17 de auditoría y 8 de gateway. Cero fallos, errores u omisiones. |
| RNF-08 · Reversión | Al revertir la vinculación no queda vínculo, evento ni mensaje de éxito. Al reintentar se crea un solo evento. |
| RNF-08 · Ciclo de vida | Alta, renovación, revocación, cambio de permisos y vencimiento detectado en lectura. La consulta repetida no vuelve a registrar el vencimiento. |
| RNF-42 · Integridad | Se rechaza el borrado del historial de consentimientos. El consumidor procesa dos veces el mismo identificador sin duplicar la fila de auditoría. |
| Entrega integrada | Cuatro eventos de consentimiento, cuatro recibos y cuatro eventos centrales. Coincidieron identificador, sujeto, acción, vínculo y resultado. |
| Transferencias | Seis órdenes completas, 18 eventos. Se verificó la asociación con el titular y los identificadores del outbox. |
| ASVS 16.3.1 · Accesos | Se observaron tres eventos LOGIN en total, uno del usuario principal. Persistencia activa y retención configurada en 2.592.000 segundos. |
| ASVS 16.3.2 · Rechazos | Pruebas de 401 y 403 en gateway, sin token ni ruta privada en el mensaje de auditoría. Se observó un 403 de transferencias en la ejecución integrada. |
| RNF-41 · Datos | Cero coincidencias de los marcadores de cuentas y tokens buscados en siete servicios. La tabla de credenciales siguió vacía. |
| Actualización | Se verificaron migraciones sobre datos previos, los tres modos de Compose, la separación de credenciales y la plantilla de realm de transferencias. |

**[NOTE]**
Salida agregada del recorrido con `-Scenario All -AuditEvidence`. El campo `loginRows` cuenta solo al actor principal. El campo `consentLogs` cuenta únicamente sus líneas de vinculación.

```text
OE4 consentEvents=4 verified=true
OE4 orders=6 loginRows=1 linkedProviders=2 consentLogs=3 credentialRows=0 plaintextSampleRefs=3 logMarkers=0
```

**[?]**
En esta primera ejecución quedaron pendientes la recogida efectiva de LOGIN_ERROR y cierres de sesión, el archivo protegido de rechazos del gateway, los permisos operativos de consulta y la retención acordada. La sección 8 amplía esta evidencia. La prueba de deduplicación no simula una interrupción prolongada del broker. Siguen abiertos los límites de RNF-04, RNF-38 y la reevaluación global de OE4. Este ensayo no modifica ni verifica producción.

## 8. Autenticación y archivo del gateway

**[SPEC]**
- En el realm temporal hubo tres inicios correctos. Para la cuenta principal se comprobó un `LOGIN_ERROR` con `invalid_user_credentials`, un `LOGIN` y un `LOGOUT`. La consulta de cuentas tras la salida devolvió 401 en el BFF. No se provocó un `LOGOUT_ERROR`.
- Se volvieron a comprobar seis órdenes y 18 eventos de transferencia, cuatro eventos de consentimiento coincidentes y cero coincidencias de los marcadores buscados en los registros de siete servicios.
- Pasaron las [10 pruebas del gateway](gateway-archive.csv) tras añadir el publicador. Esta ejecución repite las ocho pruebas anteriores del módulo y añade dos. No se suman las diez al total de la sección 7.
- En el broker integrado se verificaron los permisos de `gateway.access`. El gateway puede escribir y consultar metadatos. Auditoría puede leer y consultar metadatos. El tópico usa `LogAppendTime`, `cleanup.policy=delete` y `retention.ms=2592000000`.
- Tras reiniciar el gateway, el usuario `audit` recuperó dos registros con el grupo `audit-gateway-v1`. Uno correspondía al 401 anónimo y otro al 403 del usuario de lectura. Ambos cumplieron el formato permitido. El reinicio afectó al gateway, sin reiniciar Kafka.
- Se validaron los tres modos de Compose y la parametrización de un plazo de siete días en el modelo de prueba. El recorrido integrado usó los 30 días predeterminados.
- En un broker desechable con retención de 15 segundos, el primer mensaje dejó de estar disponible y el segundo siguió disponible. Los desplazamientos inicial y final pasaron de 0 y 1 a 1 y 2.

**[NOTE]**
Salida agregada de las dos verificaciones.

```text
OE4 loginErrors=1 logouts=1
OE4 consentEvents=4 verified=true
OE4 orders=6 loginRows=1 linkedProviders=2 consentLogs=3 credentialRows=0 plaintextSampleRefs=3 logMarkers=0
OE4 gatewayArchive=2 retentionDays=30 recoveredAfterRestart=true
gateway.access: expired=1 retained=1 testRetentionMs=15000
```

Para reproducir desde la raíz con Docker y datos sintéticos, ver la [guía de auditoría](../../../implementation/consent-access-audit.md).

```powershell
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence
pwsh -NoProfile -File scripts/transfer/test-gateway-retention.ps1
```

**[?]**
La prueba acelerada se limita a la disponibilidad lógica de los registros. La ventana de 30 días es una propuesta técnica. No se esperaron 30 días ni se verificó el borrado físico. Faltan la decisión del equipo sobre conservación, los permisos de los operadores y la comprobación en el entorno de entrega. Persisten los riesgos de pérdida de la copia asíncrona, administración privilegiada, réplica única y transporte interno sin cifrar.

## 9. RNF-04 y RNF-38 · Protección de datos

**[SPEC]**
Se contrastó el Documento Final, versión 19.0 con la rama local `codex/oe4-verification`. GitHub confirmó `3262d23` como base de main. Las pruebas incluyen los cambios locales de auditoría. El entorno fue desechable, con datos sintéticos. No se inspeccionaron discos, credenciales ni tráfico de producción.

### 9.1 Protección en tránsito

**[SPEC]**
| Trayecto | Evidencia | Qué falta para acreditar RNF-04 |
|---|---|---|
| Navegador, túnel y origen | El [perfil de producción](../../../../deploy/compose.production.yml) prevé acceso público HTTPS y entrega local a Caddy por HTTP. [Caddy](../../../../deploy/Caddyfile.tunnel) reenvía a web y Keycloak por HTTP. | Comprobar HTTPS público en la entrega y proteger los saltos locales que llevan sesiones, formularios y tokens. Incluir el destino del túnel gestionado fuera del repositorio. |
| Web, gateway y servicios | [Compose](../../../../deploy/compose.yml) indica HTTP al gateway. El gateway usa descubrimiento. [Consultas](../../../../apps/backend/query-service/src/main/resources/application.yml) y [Transferencias](../../../../deploy/compose.transfer.yml) usan HTTP a Consentimientos e Integración. Integración usa HTTP con los tres simuladores. | Proteger las rutas de aplicación, incluidas las resueltas por descubrimiento. Comprobar el destino efectivo, la identidad del servidor y el rechazo de conexiones sin protección. |
| Eventos | El [Kafka privado](../../../../deploy/compose.transfer-kafka.yml) autentica y aplica permisos con SASL_PLAINTEXT. | Usar SASL_SSL o protección equivalente manteniendo los permisos por tópico. Verificar qué datos circulan por otros canales auxiliares antes de incluirlos en el dictamen. |
| Persistencia | PostgreSQL del laboratorio informó `ssl=off`. En una captura, ninguna de 73 conexiones TCP de las bases de aplicación usaba TLS. | Proteger las conexiones de datos, incluida la de Keycloak, y repetir la lectura de [pg_stat_ssl](https://www.postgresql.org/docs/17/monitoring-stats.html#MONITORING-PG-STAT-SSL-VIEW). Es un control complementario a los trayectos explícitos de RNF-04. |

**[NOTE]**
RNF-04 queda parcial. El mecanismo queda abierto en el TFM. Se recomienda [TLS con validación del servidor](https://cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Security_Cheat_Sheet.html) o un canal equivalente que cubra cada salto. Un túnel de entrada, una red Docker privada o un token firmado por sí solos dejan pendientes los saltos internos. Se pueden posponer mTLS generalizado y una malla de servicios.

### 9.2 Almacenamiento y lectura por servicio

**[SPEC]**
Para repetir la medición, ejecutar el recorrido de la sección 8 en el laboratorio. En una copia temporal de `scripts/transfer/verify.ps1`, insertar la siguiente línea antes de la llamada a `Test-GatewayArchive`, dentro del bloque de auditoría. El proyecto se retira al finalizar. Las [consultas de solo lectura](data-protection.sql) requieren acceso administrativo al laboratorio.

```powershell
Get-Content docs/results/oe4/2026-12-21/data-protection.sql -Raw | docker exec -i "$project-postgres-1" psql -X -U postgres -d postgres -At
```

| Dato | Resultado observado |
|---|---|
| Tokens de proveedor | Cero filas en `provider_credential`. El esquema prevé columnas binarias. No se ejercitó un flujo de almacenamiento de tokens reales. Los tokens de sesión de Keycloak y los secretos técnicos se evalúan por separado bajo RNF-05 y T-07. |
| Consentimientos | Las siete referencias externas de `linked_account` tenían formato completo de Sim-A o Sim-B y diferían de la máscara. Entre roles de aplicación solo `consent` tenía conexión y lectura de ambas tablas. |
| Transferencias | Seis de seis intenciones ya consumidas conservaban las dos referencias externas completas. Solo `transfer` tenía lectura entre roles de aplicación. La [validación de la intención](../../../../apps/backend/transfer-service/src/main/java/com/interwallets/transfer/application/TransferIntentService.java) compara ambas referencias al confirmar. Los cinco minutos de vigencia no eliminan la fila. |
| Separación de bases | El único permiso CONNECT de un rol de inicio de sesión sin privilegios de superusuario sobre una base de aplicación ajena fue `audit_app` en `interwallets_audit`, previsto en la migración. Esta comprobación mide permisos SQL directos y efectivos en la muestra. No cubre administradores, copias ni autorizaciones HTTP. |
| Otros registros | Tras la entrega de eventos se buscaron seis marcadores sintéticos en seis órdenes, 18 mensajes de salida y 22 registros de auditoría. Cero coincidencias. El sondeo temprano vio cuatro filas en Auditoría antes de completarse la entrega. La búsqueda no cubre cualquier dato sensible ni todos los almacenes. |

**[NOTE]**
RNF-38 queda parcial. Se propone clasificar como sensibles las referencias completas asociables a un titular o una operación. El equipo debe confirmar el alcance, incluidos los datos sintéticos de simuladores. La lectura por SQL acredita el formato visible para la aplicación. El cifrado físico del volumen sigue sin comprobarse. La [guía de almacenamiento de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html) distingue la protección frente a pérdida del soporte de la protección ante acceso lógico.

### 9.3 Decisión recomendada para OE4

**[?]**
1. Para declarar RNF-38 completo, minimizar las copias. En Transferencias, evaluar una huella autenticada con clave por intención que permita comparar origen y destino sin conservar las referencias completas. Probar que sustituir la cuenta sigue invalidando la operación y definir la purga de intenciones vencidas o consumidas. En Consentimientos se necesita recuperar el identificador. Acreditar cifrado adecuado para T-07 o añadir cifrado autenticado con claves separadas de los datos. Cubrir registros existentes, unicidad por vínculo y recuperación. Repetir las pruebas de permisos y verificar copias y exportaciones según su alcance.
2. Para declarar RNF-04 completo, cerrar los tramos anteriores y repetir el flujo integrado con validación de certificados y sin retorno a HTTP. Conservar evidencias por canal. La red privada solo reduce la exposición.
3. Para OE4, actualizar T-07 y la trazabilidad de los demás controles. Vincular análisis estático, dependencias, pruebas de acceso y pruebas dinámicas a la versión de entrega. Revisar hallazgos y riesgos residuales según RNF-45. Si se aplaza una protección exigida, declarar el requisito y el alcance de OE4 parciales.
4. Pueden quedar para trabajo futuro la bóveda de tokens de proveedores reales mientras no se persistan, un gestor de claves empresarial, mTLS universal y una malla de servicios. Mantener desde ahora la separación y custodia de las claves que sí se utilicen.

## 10. RNF-38 tras la implementación local

**[SPEC]**
Se repitió el recorrido de la sección 8 con las migraciones Java V4 de Consentimientos y V9 de Transferencias. La [guía operativa](../../../implementation/reference-protection.md) describe las claves, la actualización y los ensayos. Las [consultas](data-protection.sql) ahora admiten los esquemas anterior y nuevo.

| Control | Antes | Después |
|---|---|---|
| Referencias vinculadas | 7 legibles | 7 protegidas mediante AES-GCM, sin coincidencias de los marcadores |
| Intenciones consumidas | 6 pares completos | 6 sin referencias ni huellas después de confirmar |
| Roles de aplicación con lectura SQL | consent y transfer en sus tablas respectivas | Se mantiene la separación |
| Tokens de proveedor persistidos | 0 | 0 |
| Marcadores en órdenes, salida y auditoría | 0 | 0 |
| Regresión de negocio | 6 órdenes y 18 eventos de transferencia | 6 órdenes verificadas con débito, crédito y 3 eventos por orden. Coincidieron también los 4 eventos de consentimiento. |

Los [informes de los cinco módulos](reference-tests.csv) suman 229 pruebas, sin fallos, errores ni omisiones. La ejecución final en serie reutilizó los resultados vigentes de cuatro módulos y ejecutó Auditoría. El recorrido integrado terminó con código 0. Los sondeos SQL previos a la entrega completa de mensajes no se utilizan como recuento final de auditoría.

```text
RNF38 readers=consent,transfer orderMarkers=0 outboxMarkers=0 auditMarkers=0
RNF38 accounts=7 protected=7 consumedCleared=6 intentMarkers=0
OE4 orders=6 loginRows=1 linkedProviders=2 consentLogs=3 credentialRows=0 plaintextSampleRefs=0 logMarkers=0
OE4 gatewayArchive=2 retentionDays=30 recoveredAfterRestart=true
```

**[NOTE]**
Las pruebas sobre datos previos comprobaron la recuperación y autenticidad de referencias, la unicidad por vínculo, el rechazo de una clave incorrecta, las huellas de intenciones pendientes y la purga al vencer. La sustitución del destino después de revisar la intención se rechazó antes del débito. Se repitió el envío sin duplicar el débito. Se corrigió el orden de las cuentas tras detectar que el índice nuevo podía alterar la presentación. Un recorrido previo respondió 502 al vincular. No se aisló su causa y el recorrido final pasó sin flexibilizar las comprobaciones.

**[?]**
Queda verificado el control de las referencias persistidas del prototipo en las dos bases. La prueba no ejercitó tokens de proveedores reales ni acredita cifrado de soportes, copias históricas, datos de los simuladores o despliegue efectivo. RNF-04 y la evaluación global de OE4 siguen abiertos.

## 11. Historial de cambios

**[NOTE]**
- 1.5.0 · Resultados posteriores a la protección de referencias y minimización de intenciones.
- 1.4.0 · Verificación de RNF-04 y RNF-38 con permisos, canales y referencias de cuenta.
- 1.3.0 · Verificación de accesos y caducidad del archivo del gateway.
- 1.2.0 · Auditoría transaccional, traslado a Kafka, accesos de Keycloak y rechazos de gateway.
- 1.1.0 · Ensayo integrado, prueba de privacidad de consentimientos y reproducción de la reversión.
- 1.0.0 · Revisión conjunta de los PR #50 y #58, pruebas de regresión e identificación de límites de la evidencia de OE4.
