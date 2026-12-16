# Integración 4 · Ensayo de activación

**Versión 1.1.0** · InterWallets · Fases 8.1 a 8.2.1

## AI READING INSTRUCTION

Leé [SPEC] para reproducir el ensayo, [NOTE] como evidencia histórica y [?] como controles pendientes.

## 1. Inventario de solo lectura

**[NOTE]** [Runner check del 16 de diciembre de 2026](https://github.com/tfe-interwallets/interwallets/actions/runs/49712757559) sobre el despliegue `7cc7a54`. Las consultas de PostgreSQL se ejecutaron en transacciones de solo lectura con límites de tiempo y devolvieron cantidades. Los conteos de roles directos pueden corresponder a la misma persona.

- Modo demo, cuatro historiales de Flyway correctos y mocks de Consent y Query desactivados.
- Keycloak 26.8.2 con dos usuarios habilitados, ninguno con OTP. Un usuario con rol directo wallet-user y uno con wallet-viewer. Cliente web habilitado y mapper de audiencia presente por nombre. Sin cliente técnico habilitado, scopes técnicos, flujos iw ni mapper OTP de referencia.
- Un titular vinculado con dos cuentas en un vínculo. Sin cuentas compartidas detectadas ni permisos TRANSFER vigentes. Sin órdenes, operaciones abiertas ni eventos de Transfer pendientes.
- Bash y Ed25519 disponibles. La consulta de Docker sin las credenciales del despliegue no confirmó el manifiesto. La petición autenticada a GHCR con permiso de lectura confirmó el digest de la imagen OTP. No se descargaron sus capas.
- El runner informó cuatro CPU y 7,59 GiB para Docker. Los 17 contenedores del proyecto sumaron 4,39 GiB en esa muestra. Esto no mide los picos de consumo ni la memoria libre del equipo.

## 2. Ensayo aislado

**[SPEC]** Desde la raíz con Node 24, Docker Desktop en contexto local `desktop-linux` y la imagen OTP construida con el código a ensayar. El laboratorio usa el mismo nombre de imagen que el ensayo empaquetado de la fase 7.3.

```powershell
docker --context desktop-linux build --target keycloak-otp -t iwverify-keycloak:phase73 -f apps/backend/Dockerfile .
node scripts/transfer/test-activation.mjs
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
bash scripts/transfer/test-deploy.sh
```

El ensayo levanta un Keycloak desechable con H2 y el realm base de demostración. Publica un puerto aleatorio de loopback. Usa datos sintéticos y genera secretos y un par Ed25519 en memoria. No lee el archivo privado del despliegue. El contenedor y su volumen anónimo se eliminan al finalizar.

1. Comparar la configuración actual con el realm de referencia mediante la API administrativa. La vista previa acepta únicamente GET.
2. Crear los tres scopes técnicos, el cliente confidencial, el mapper de OTP y los flujos. Restringir transfers:write a wallet-user. Mantener el flujo de navegador original durante la preparación.
3. Repetir la operación sin escrituras, obtener un token por Client Credentials y comprobar audiencia y permisos. Ensayar el cambio del flujo y la vuelta al original. Contrastar identificadores de usuarios, cliente y URL.
4. Simular una respuesta de la API con ocho dígitos y exigir su rechazo. Verificar en la exportación local sin usuarios los valores que la API oculta. El archivo queda dentro del contenedor temporal de verificación y se analiza en memoria.

## 3. Acceso y titularidad

**[SPEC]** Para ensayar el acceso en Windows con Chrome y la instalación de Playwright CLI usada en [la matriz de integración](integration-4-e2e-results.md), ejecutar desde la raíz tras preparar la imagen anterior.

```powershell
$env:IW_PLAYWRIGHT = Join-Path (npm root -g) '@playwright/cli/node_modules/playwright'
node --test scripts/transfer/test-review.mjs
node scripts/transfer/test-activation.mjs --login
```

**[NOTE]** Playwright abre contextos independientes para el titular y el lector sintéticos. El cliente web utiliza Authorization Code con PKCE S256. Un servidor temporal de loopback recibe el retorno en un puerto aleatorio y el ensayo canjea el código en Keycloak. Comprueba nivel 2, fecha de OTP, lectura y alcance de escritura. El segundo acceso del titular prueba un código inválido y espera otro intervalo para evitar reutilizar el de enrolamiento. El ensayo cubre Keycloak y el cliente OIDC. La sesión de Next.js, Cloudflare y el envío de dinero quedan fuera.

**[NOTE]** El [cruce del 16 de diciembre](https://github.com/tfe-interwallets/interwallets/actions/runs/49716826456) comparó identificadores con una sal efímera dentro del runner. El único titular vinculado coincide con un usuario habilitado con rol directo wallet-user, sin platform-admin directo. Las dos filas vinculadas pertenecen a B y coinciden en proveedor, cuenta y moneda con el catálogo principal. A no tiene vínculos activos. Ningún usuario reúne el perfil de lector exclusivo por roles directos.

**[NOTE]** [ProviderLinkService](../../../apps/backend/consent-service/src/main/java/com/interwallets/consent/application/ProviderLinkService.java) sincroniza las cuentas faltantes al ampliar el consentimiento de un vínculo existente. El cruce agregado no identifica qué variantes de moneda están vinculadas.

**[?]** Confirmar privadamente roles efectivos y titularidad antes de configurar TRANSFER_PRIMARY_SUBJECT. Mantener los sujetos opcionales vacíos hasta identificar perfiles distintos. Conservar el vínculo de B. Para operar en ARS, comprobar la incorporación de B10003 mediante el flujo de consentimiento, vincular A y otorgar los permisos correspondientes.

## 4. Ejecución en Actions

**[SPEC]** [Transfer activation rehearsal](../../../.github/workflows/transfer-activation.yml) ejecuta el laboratorio en Ubuntu de GitHub con Docker local, Chrome y datos sintéticos en las PR que modifican los archivos vigilados. También se puede iniciar manualmente desde main. No recibe secretos de producción ni sube exportaciones. Las escrituras administrativas y la reversión del login ocurren únicamente dentro del laboratorio.

**[SPEC]** La opción review está apagada de manera predeterminada y solo se admite en una ejecución manual desde main. Antes de habilitarla, proteger el entorno transfer-review con revisores y limitarlo a main. Definir TRANSFER_REVIEW_ENABLED=true únicamente en ese entorno. El paso adicional exige que haya pasado el laboratorio y que el runner sea deploy-runner.

El operador debe disponer previamente de acceso administrativo de lectura por la ruta HTTPS autorizada de Caddy. Proveer al usuario del runner un token de lectura de corta duración en `~/interwallets/private/transfer-review.token` fuera del checkout, con acceso restringido, justo antes de autorizar el paso. Retirarlo al finalizar. No guardar credenciales administrativas permanentes ni modificar las redes permitidas para este ensayo.

El inventario limita las consultas a GET sobre el realm, clientes, scopes, permisos y flujos previstos. No sigue redirecciones ni consulta usuarios. Si el acceso está bloqueado, falta autorización o la configuración difiere, detener la revisión. Los campos ocultos requieren verificación independiente. No hay ninguna opción para aplicar cambios remotos.

## 5. Antes de pasar a prepare

**[?]** Seguir la [guía de despliegue](production.md). Confirmar acceso administrativo de recuperación, titular real y roles efectivos, consentimiento y enrolamiento TOTP. No deducir el titular por el rol ni ampliar permisos automáticamente. Actualizar el respaldo y comprobar la restauración. Revisar recursos bajo carga.

**[SPEC]** El laboratorio carece de conexión administrativa al servidor. La reversión ensayada restablece el flujo del navegador. Los objetos creados permanecen hasta destruir el laboratorio. Si hay una configuración parcial o incompatible, revisarla antes de reintentar. No marcar TRANSFER_REALM_VERIFIED a partir de este ensayo. Las pruebas con usuarios reales y la activación del broker y de la web requieren una etapa posterior autorizada.
