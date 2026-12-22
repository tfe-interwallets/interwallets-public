# OE4 · Verificación local de RNF-04
**Version 1.1.0** · InterWallets · 22/12/2026 (Argentina)

Ver la [reevaluación global de OE4 y los pendientes de E3 y E4](security-review.md).

---

## AI READING INSTRUCTION

Leé `[SPEC]` para los resultados del laboratorio, `[NOTE]` para el alcance y `[?]` para la comprobación pendiente en destino.

---

## 1. Alcance y resultado

**[SPEC]**
Se ejercitó la rama local `codex/oe4-verification` con datos sintéticos, Compose y certificados efímeros. Se tomó como referencia la [situación anterior](../2026-12-21/README.md) y el requisito de protección frente a interceptación y alteración entre cliente, gateway, servicios y simuladores del Documento Final 19.0.

| Comprobación | Resultado |
|---|---|
| Web, Keycloak, Eureka, gateway, cinco servicios y tres simuladores | 12 conexiones HTTPS con validación del certificado y rechazo de HTTP en el mismo puerto |
| Descubrimiento | 6 registros en estado UP con nombre esperado, puerto seguro activo y puerto no seguro deshabilitado |
| Certificados incorrectos en el gateway | El cliente rechazó el nombre de destino incorrecto y la autoridad desconocida |
| Entrada de Caddy | 200 en el documento de descubrimiento de Keycloak y 401 en la consulta de cuentas sin sesión, por los dos destinos HTTPS |
| PostgreSQL | Antes, 0 de 73 conexiones TCP cifradas. En esta captura, 74 de 74 con TLS en ocho bases. El servidor rechazó el intento explícito sin TLS. |
| Kafka y Redis | TLS verificado en los puertos de cliente y controlador de ambos brokers y en Redis. Producción y consumo con SASL_SSL en el broker privado. |
| Salud | Los diez destinos HTTPS del perfil de despliegue respondieron 200 al consultarlos desde la red de aplicación |
| Regresión integrada | Seis órdenes completadas, seis débitos, seis créditos y 18 eventos. Cuatro eventos de consentimiento conciliados. Se mantuvieron siete cuentas protegidas y seis intenciones consumidas sin huellas. |
| Acceso y archivo | Un intento fallido y un cierre del actor, rechazo tras salir, dos rechazos del gateway recuperados tras reiniciar el servicio |

**[NOTE]**
El primer recorrido completo registró un 502 en una carga de cuentas, aunque completó las operaciones. Se añadió la comprobación de los registros de Eureka antes del recorrido. No se repitió el 502 en la ejecución final. La secuencia observada no identifica por sí sola la causa del incidente.

## 2. Reproducción y evidencia

**[SPEC]**
Seguí la [guía operativa](../../../implementation/internal-tls.md). El recorrido `pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence` terminó con código 0. También se validaron los modelos de Compose en tres modos, la emisión de certificados, su comprobación previa y la sintaxis de las configuraciones de Caddy para VPS y túnel.

```text
RNF04 https=12 httpRejected=true wrongHostRejected=true unknownCaRejected=true edgeRoutes=2 redisTLS=true generalKafkaTLS=2
RNF04 secureDiscovery=6
RNF04 privateKafkaTLS=2
RNF04 postgresTCP=74 encrypted=74 databases=8 postgresPlainRejected=true
OE4 loginErrors=1 logouts=1
OE4 consentEvents=4 verified=true
RNF38 readers=consent,transfer orderMarkers=0 outboxMarkers=0 auditMarkers=0
RNF38 accounts=7 protected=7 consumedCleared=6 intentMarkers=0
OE4 orders=6 loginRows=1 linkedProviders=2 consentLogs=3 credentialRows=0 plaintextSampleRefs=0 logMarkers=0
OE4 gatewayArchive=2 retentionDays=30 recoveredAfterRestart=true
```

Los [resultados de los cinco módulos](transport-tests.csv) suman 229 pruebas ejecutadas, sin fallos, errores ni omisiones. Se forzó la repetición de cada tarea de prueba en serie.

```powershell
./gradlew.bat :backend:consent-service:test --rerun :backend:transfer-service:test --rerun :backend:common-security:test --rerun :backend:api-gateway:test --rerun :backend:audit-service:test --rerun --max-workers=1 --no-parallel --continue --console=plain
```

## 3. Límites de la conclusión

**[?]**
RNF-04 queda verificado para los canales del perfil integrado ensayado. El navegador usó certificados de laboratorio y se probaron los dos destinos de Caddy por separado. No se desplegó la rama, no se configuró Cloudflare y no se probó tráfico real del túnel. Antes de extrapolar el resultado, verificar el despliegue efectivo, los certificados públicos y la autenticación en destino. No extender la conclusión a los perfiles de desarrollo o a la evaluación completa de OE4.

## 4. Historial de cambios

**[NOTE]**
- 1.1.0 · Enlace al contraste de las 19 amenazas.
- 1.0.0 · Evidencia de transporte protegido y regresión integrada.
