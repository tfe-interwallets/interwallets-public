# Integración 4 · Verificación de transferencias entre cuentas propias

**Versión 1.1.0** · InterWallets · 2026-12-17

## AI READING INSTRUCTION

Leé [SPEC] como criterio de aceptación, [NOTE] como evidencia y [?] como limitación pendiente.

**[NOTE]**
La [matriz del bloque 3](transfer-evidence.md) documenta la ejecución posterior con la imagen OTP empaquetada y distingue la evidencia local de la obtenida en el servidor.

## 1. Cómo reproducir el ensayo

**[SPEC]**

Desde la raíz del monorepo, con PowerShell 7, JDK 25, pnpm 10.33.3, Docker Desktop con Compose v5, Chrome y Playwright instalado con `@playwright/cli`. Usar un proceso nuevo para que las variables de entorno efímeras duren solo lo que dure el ensayo.

```powershell
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario Smoke -Demo
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario Smoke
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All
```

La primera orden debe fallar porque la demo acepta el envío en memoria. Smoke integrado verifica ARS 100 de A-0001 a B10003. All incluye los dos sentidos de los tres pares. El verificador usa el módulo Playwright de la instalación de la CLI para mantener los secretos fuera de la línea de comandos. Aprovisiona un proyecto Compose con nombre aleatorio y un volumen nuevo. Genera credenciales y claves Ed25519 en memoria. Solo publica la web y Keycloak en la interfaz de loopback. El broker SASL/PLAIN se limita a la red de ensayo. Este perfil requiere un broker aislado, sin tráfico ni datos reales.

El navegador resuelve el nombre interno de Keycloak solo durante la prueba. Se autentica con el usuario sintético y registra su segundo factor. Los permisos se conceden mediante el BFF con las cookies del contexto de Playwright. El formulario, la revisión, la confirmación y el historial se prueban en la interfaz. La comprobación de saldos se hace contra Query a través del BFF. Cada confirmación se repite con la misma clave. La prueba consulta los comprobantes, movimientos y eventos por orden, referencia y correlación. Al finalizar se retiran los contenedores, la red y el volumen de ese proyecto.

## 2. Evidencia

**[NOTE]**

- Control negativo verificado. La demo respondió al POST y la tabla de órdenes quedó vacía. Se obtuvo el error esperado «No se acreditó una única transferencia persistente».
- En la primera corrida integrada se completaron cuatro órdenes en ARS y dos en USD. Transfer publicó 18 eventos. Audit descartó los 18 al consultar una cabecera incorrecta. La prueba de regresión reprodujo el problema. Se sustituyó el texto de la cabecera por `KafkaHeaders.RECEIVED_KEY`.
- Repetición posterior a la corrección con `-Scenario All` y salida 0. Se observaron seis órdenes completadas, seis débitos, seis créditos y 18 eventos de auditoría. Se comprobaron la variación de ambos saldos, el movimiento asociado a cada comprobante, la secuencia 1–3 por orden y la correlación. Los reenvíos con clave idéntica devolvieron el mismo identificador.

| Origen | Destino | Moneda | Diferencia de origen | Diferencia de destino | Orden sintética, prefijo |
| --- | --- | --- | ---: | ---: | --- |
| A-0001 | B10003 | ARS | −100 | +100 | 4839e895 |
| B10003 | A-0001 | ARS | −100 | +100 | 7f0ca33c |
| A-0001 | A-0003 | ARS | −100 | +100 | 9a7aa018 |
| A-0003 | A-0001 | ARS | −100 | +100 | 0c17dd1b |
| A-0002 | B10001 | USD | −100 | +100 | d5779a66 |
| B10001 | A-0002 | USD | −100 | +100 | 3bd5d6e5 |

**[NOTE]**

- La prueba de acceso verificó catálogo vacío con READ, ampliación a TRANSFER, rechazo del lector, titular distinto, UUID desconocido, origen igual al destino, monedas distintas y confirmación sin intención.
- Las pruebas de Transfer con PostgreSQL y proveedor de prueba cubren pérdida de respuesta, reinicio, consulta manual, espera automática, compensación y revocación parcial. El límite de 300 segundos del segundo factor se probó con reloj controlado. El ensayo de navegador no simula una caída real de un proveedor ni espera cinco minutos.
- La cuenta B10001 continúa en USD. Solo el simulador B utiliza su saldo contable como límite de débito. La información de Query mantiene su tipo original.
- Los resultados de prueba dependen del perfil aislado. Las variables de firma y las identidades técnicas del ensayo no se distribuyen para otros entornos.

## 3. Controles del repositorio

**[NOTE]**

- `pnpm exec nx show projects`, `pnpm lint`, `pnpm typecheck` y `pnpm test:web` finalizaron correctamente. Vitest ejecutó 116 pruebas. ESLint indicó seis advertencias por símbolos sin uso en el menú de perfil.
- `pnpm build` falló inicialmente al resolver la clase principal de cuatro servicios con resultados en caché. Con `NX_SKIP_NX_CACHE=true`, completó las 186 tareas. Nx señaló como intermitentes los empaquetados bootJar de Transfer, Integration y Consent.
- `pnpm format:check` sigue fallando por ocho archivos. Se comparó cada hash con `9b504ef`. Todos coinciden con la base. Se listan con rutas relativas a `apps/web`.

```text
app/(private)/balances/_components/balances-components.test.tsx
app/(private)/wallets/_components/wallet-card.test.tsx
app/(public)/login/_components/access-form.tsx
app/api/bff/[...path]/route.test.ts
lib/access/auth.test.ts
lib/access/session-policy.test.ts
lib/access/session-policy.ts
lib/server/auth-token.test.ts
```

## 4. Revisión de la rama

**[NOTE]**

Se reprodujeron y corrigieron tres casos. Consent mantiene el historial de vínculos revocados y comprueba el permiso vigente del mismo usuario, proveedor, cuenta externa y moneda al recuperar una orden. Transfer conserva en PostgreSQL la obligación de reconfirmar si se pierde el permiso mientras se investiga un débito incierto. La configuración integrada exige persistencia, verificación automática y outbox habilitados. Los puertos de los tres simuladores se retiraron del modelo Compose de prueba y se confirmó su aislamiento con `docker ps`.

Las tres pruebas de regresión fallaron antes de los cambios y pasaron después. La ejecución final de `./gradlew.bat test --rerun-tasks --offline --console=plain --max-workers=4` completó las 60 tareas en 3 min 3 s. Los informes XML registraron 214 pruebas, incluidas 78 de Transfer y 35 de Consent, sin errores, fallos ni omisiones. Se repitió la matriz All con las correcciones y se comprobaron las seis órdenes y sus 18 eventos.

## 5. Estabilización de la fase 7.1

**[NOTE]**

- Las regresiones iniciales reprodujeron la excepción al solicitar el token técnico, la ausencia de reconfirmación ante el vencimiento del factor y la falta del titular en la respuesta de Consent. Se comprobó la recuperación del crédito y de la devolución sin intentos previos de envío y la reconfirmación de un único débito sobre la orden original.
- Se utilizaron PostgreSQL y respuestas controladas del emisor y de Integration. La prueba directa del controlador comprobó una ventana de 60 segundos y un factor de 90 segundos sin invocar al proveedor. El navegador empleó el flujo normal con Keycloak.
- Ejecutar Gradle y el build de Nx en serie desde la raíz. La ejecución simultánea produjo errores de lectura en cuatro tareas. Se corrigió además una expectativa duplicada de titular en el test de Integration. La repetición con `./gradlew.bat test --offline --console=plain --max-workers=3` finalizó correctamente. Los XML registraron 261 pruebas, 91 de Transfer, sin fallos, errores ni omisiones.
- Pasaron las 117 pruebas web, el control de tipos y las 186 tareas del build de Nx. Nx marcó como intermitentes las pruebas de Audit, Eureka y Gateway.
- Se repitió `-Scenario All` con salida 0 en un proyecto Compose aislado. Se verificaron seis órdenes, seis débitos, seis créditos y 18 eventos de auditoría.

## 6. Cierre local del 17 de diciembre de 2026

**[NOTE]**
Para reproducir la corrida de seis envíos con el proveedor OTP empaquetado, ejecutar desde la raíz en un proyecto Docker aislado.

```powershell
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PackagedOtp
```

La ejecución finalizó con código 0. La [matriz de evidencias](transfer-evidence.md) detalla las seis órdenes y sus controles. La prueba autenticada en producción sigue pendiente hasta obtener la contraseña de prueba.

## 7. Regresión del bloque 3

**[SPEC]**
Con Docker Desktop local en ejecución, usar el siguiente comando desde la raíz. La opción `-Concurrency` requiere `All` con la integración real de los simuladores y rechaza `-Demo`.

```powershell
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -PackagedOtp -Concurrency
```

**[NOTE]**
El [recorrido de Playwright](../../../scripts/transfer/transfer-flow.js) verifica que las cuentas ajenas e inexistentes devuelvan `account_unavailable`, las monedas distintas `currency_mismatch`, la misma cuenta `same_account` y los fondos insuficientes `insufficient_funds`. En todos los casos se exige HTTP 400 sin datos adicionales.

Tras los seis envíos de ida y vuelta, el ensayo prepara dos intenciones distintas de USD 300 desde A-0002 hacia B10001. Confirma ambas en paralelo con claves diferentes a través del BFF y consulta el historial del titular. El [verificador SQL](../../../scripts/transfer/verify.ps1) contrasta las órdenes, los movimientos y los saldos en las tres bases. Si una solicitud falla antes del registro, el ensayo no acredita el criterio de dos estados finales de RF-30.

**[NOTE]**
Ejecución local del 17 de diciembre de 2026 sobre el código de `0b109fb` y el ensayo de `3608b72`, con salida 0. Se retiraron los contenedores, las redes y los volúmenes del proyecto de prueba.

| Grupo | Resultado observado |
| --- | --- |
| Acceso | Sesión iniciada con TOTP. El lector recibió 403 y el permiso READ no habilitó cuentas de envío. |
| Validación | Se verificaron los cinco casos HTTP 400 y el rechazo del envío directo sin intención. |
| Seis envíos secuenciales | Cuatro en ARS y dos en USD. Seis débitos, seis créditos y 18 eventos correlacionados. Cada reenvío recuperó la misma orden. |
| Dos confirmaciones simultáneas | Una orden completada y otra rechazada por saldo insuficiente. Ambas aparecieron en el historial. Se registraron un débito y un crédito de USD 300. |
| Saldos del caso RF-30 | A-0002 pasó de USD 480 a USD 180. B10001 pasó de USD 9.876,54 a USD 10.176,54. Se conservó el total de USD 10.356,54. |

La comprobación de tres eventos por orden se aplica a los seis envíos secuenciales. El caso concurrente comprueba estados, movimientos y saldos. El 502 inicial observado en la corrida anterior del bloque 2 no se reprodujo en esta ejecución.

## 8. Historial de cambios

**[NOTE]**
- 1.1.0 · Verificación de códigos de rechazo y escenario concurrente RF-30 en Docker.
- 1.0.3 · Cierre local con TOTP empaquetado y alcance de la validación en producción.
- 1.0.2 · Resultados de la fase 7.1 y verificación de la recuperación previa al envío.
- 1.0.1 · Correcciones de recuperación, guardia de configuración y repetición completa.
- 1.0.0 · Ensayo reproducible, control negativo y evidencia de la matriz de seis órdenes.
