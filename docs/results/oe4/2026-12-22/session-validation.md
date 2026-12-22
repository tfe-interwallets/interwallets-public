# T-19 · Sesión y roles en el gateway
**Version 1.0.0** · InterWallets · 22/12/2026

## AI READING INSTRUCTION

Leé [SPEC] para el resultado y [NOTE] para los límites del ensayo.

## 1. RNF-37 en el perfil integrado

**[SPEC]**
En la rama local codex/oe4-verification sobre 3262d23, el [gateway](../../../../apps/backend/api-gateway/src/main/java/com/interwallets/gateway/SessionValidationConfiguration.java) comprueba primero la firma, el emisor, la audiencia y la validez temporal. Consulta [UserInfo de Keycloak](https://www.keycloak.org/securing-apps/oidc-layers#_userinfo_endpoint) en el emisor configurado sin reutilizar respuestas. Exige el mismo sujeto y que sigan vigentes todos los roles del realm presentes en el JWT. Un rol nuevo no amplía los permisos del token anterior.

La [prueba de integración](../../../../scripts/transfer/session-check.js) usó tres usuarios sintéticos de un realm desechable y el recurso protegido /health-secured del gateway por HTTPS. En cada comprobación quedaban más de diez segundos de vigencia. Se usó el mismo token de cada sesión antes y después.

| Sesión | Inicial | Cambio en Keycloak | Petición siguiente |
|---|---|---|---|
| A | 200 | Cierre de la sesión | 401 |
| B | 200 | Retirada de wallet-user | 401 |
| C | 200 | Sin cambios | 200 tras A y 200 tras B |

```text
T-19 initial=200,200,200 logout=401 roleRemoved=401 control=200,200 unexpired=true
```

## 2. Reproducción y alcance

**[SPEC]**
Se repitieron las cinco tareas Gradle del [ensayo anterior](README.md) con los mismos parámetros. La [nueva serie](session-tests.csv) suma 233 pruebas con cero fallos, errores u omisiones. Incluye cuatro [pruebas de sesión](../../../../apps/backend/api-gateway/src/test/java/com/interwallets/gateway/SessionValidationTests.java) sobre consulta por petición, identidad y roles, indisponibilidad del IAM y rechazo local de tokens inválidos.

Desde la raíz, con los requisitos de la [guía del laboratorio](../../../implementation/internal-tls.md), ejecutar `pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence`. La comprobación de T-19 se realiza tras la prueba de recuperación del archivo. El cliente temporal y sus usuarios solo existen en el proyecto aislado. El flujo de navegador verifica por separado el cierre y la denegación en el BFF.

La ejecución terminó con código 0. Se conciliaron seis órdenes, seis débitos, seis créditos, 18 eventos de operación y cuatro de consentimiento. Se recuperaron dos rechazos tras reiniciar el gateway. Se mantuvieron siete referencias protegidas, seis intenciones consumidas sin referencias y cero coincidencias de los marcadores seleccionados. Se verificaron 12 destinos HTTPS y 74 de 74 conexiones TCP cifradas en PostgreSQL.

**[NOTE]**
El navegador registró un 502 en /api/bff/transfers/accounts durante el recorrido. No se determinó su causa. La muestra de T-19 se obtuvo directamente del gateway y se conserva separada de esa observación.

El cliente del gateway necesita alcance openid y el mapper realm roles debe publicar realm_access.roles en UserInfo y en el token. Para instalaciones existentes, actualizar el mapper del ámbito roles antes de activar el gateway y validar la exportación con [test-realm.ps1](../../../../scripts/transfer/test-realm.ps1) en el perfil de transferencias. Las plantillas de ambos realms incluyen esta configuración.

Cada petición con JWT válido añade una consulta al IAM. Una respuesta inválida, un fallo de comunicación o un tiempo superior a dos segundos impiden el acceso con 401. Medir el impacto antes de reutilizar métricas de rendimiento anteriores. El control actúa en el gateway y depende del estado actual de Keycloak. No mantiene una lista histórica de revocación tras reasignar un rol. No se verificaron producción, acceso directo a servicios internos ni la revocación de permisos distintos de los roles del realm.

## 3. Historial de cambios

**[NOTE]**
- 1.0.0 · Ensayo integrado de T-19 para la tabla 30 y E4.
