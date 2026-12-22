# T-01 · Bloqueo temporal y recuperación de acceso
**Version 1.0.0** · InterWallets · 22/12/2026

## AI READING INSTRUCTION

Leé [SPEC] para los resultados comprobados y [NOTE] para los límites de la evidencia.

## 1. Resultado del perfil integrado

**[SPEC]**
En la rama local codex/oe4-verification, con base 3262d23 y cambios locales, se utilizó Keycloak 26.8.2, una cuenta sintética nueva y un cliente de prueba efímero en el entorno de Transferencias. Se mantuvieron los umbrales de las plantillas. El ensayo separó los fallos para distinguir el umbral de cinco de la regla de intentos rápidos. Esta última queda fuera de la prueba.

| Momento | Resultado observado | Evidencia de Keycloak |
|---|---|---|
| Fallos 1 a 4 | El contador avanzó y la cuenta siguió sin bloqueo | Cuatro errores de credenciales |
| Quinto fallo | Bloqueo temporal activo. Plazo de 60 s calculado con los tiempos del IAM | Quinto error y un evento USER_DISABLED_BY_TEMPORARY_LOCKOUT |
| Durante el bloqueo | La contraseña correcta recibió HTTP 400 con invalid_grant en el endpoint de token. La sesión de control mantuvo 200 en el gateway | LOGIN_ERROR con user_temporarily_disabled |
| Tras el vencimiento | Sin desbloqueo manual, la cuenta recuperó acceso y el contador volvió a cero | LOGIN posterior al plazo y HTTP 200 en el gateway |

## 2. Evidencia y reproducción

**[SPEC]**
Desde la raíz y con los [requisitos del laboratorio](../../../implementation/internal-tls.md), ejecutar `pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence`. El [ensayo de sesiones](../../../../scripts/transfer/session-check.js) comprueba el estado efectivo en el IAM y consulta los eventos guardados para el identificador del usuario de prueba. Solo se conservan recuentos y resultados agregados.

```text
T-01 threshold=5 priorLocks=0 locked=true durationSeconds=60 validWhileLocked=400 control=200
T-01 invalid=5 lockEvents=1 blockedErrors=1 logins=1
T-01 autoRecovery=200 gateway=200 failuresAfterLogin=0 auditVerified=true
```

Se repitió T-19 con rechazo inmediato tras cierre y retirada de rol y continuidad de la sesión independiente. El recorrido integrado verificó seis órdenes, 18 eventos de operación, cuatro de consentimiento y dos rechazos recuperados tras reiniciar el gateway.

**[NOTE]**
La comprobación directa del bloqueo usa un cliente de laboratorio. El flujo web se verifica aparte. La recuperación se acredita con el estado del IAM y el inicio de sesión posterior. No se presupone un evento específico de desbloqueo automático. La evidencia se limita al perfil ensayado. No acredita el límite de tasa por operación del gateway ni el comportamiento de producción.

## 3. Configuración de entrega

**[SPEC]**
Las plantillas de [base](../../../../apps/backend/docker/keycloak/realm-interwallets.json) y [transferencias](../../../../apps/backend/docker/transfer-realm/realm-interwallets.json) coincidieron en la política y el registro. Se añadió el evento de bloqueo al conjunto de eventos guardados. El [validador del realm](../../../../scripts/transfer/test-realm.ps1) aceptó la configuración de transferencias con los tres sujetos de referencia y rechazó cinco variantes alteradas de la política o del registro. Verificar por separado la [configuración de las instalaciones existentes](../../../implementation/consent-access-audit.md).

## 4. Historial de cambios

**[NOTE]**
- 1.0.0 · Evidencia local de T-01 para la tabla 30 y E4.
