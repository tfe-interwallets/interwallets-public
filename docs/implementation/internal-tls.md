# RNF-04 · Transporte protegido
**Version 1.0.0** · InterWallets · 22/12/2026

---

## AI READING INSTRUCTION

Leé `[SPEC]` para activar y verificar el perfil. `[NOTE]` explica las decisiones. `[?]` indica qué falta comprobar en destino.

---

## 1. Alcance y activación

**[SPEC]**
El [despliegue](../../deploy/scripts/deploy.sh) agrega [TLS](../../deploy/compose.tls.yml) y [controles HTTPS](../../deploy/compose.tls-health.yml) después de las capas funcionales. Se aplica a la VPS y al despliegue detrás del túnel. El laboratorio de transferencias usa la misma configuración de transporte con puertos temporales. Los perfiles de desarrollo de la raíz, `compose.local.yml`, DAST local y el laboratorio independiente de resiliencia conservan sus configuraciones de prueba. No usar esos perfiles para acreditar RNF-04 ni para datos reales.

1. Prepará el archivo privado `deploy/.env` con los dominios reales y los secretos del entorno, incluidas las [claves de referencias](reference-protection.md). No copies secretos al repositorio ni al contexto de compilación.
2. En la máquina destino, desde `deploy/`, ejecutá `bash scripts/provision-tls.sh`. El script crea `tls/` con permisos restringidos y falla si ya existe. Para otra ruta privada usá `IW_TLS_DIR`. En Windows limitá también los permisos NTFS a la cuenta del despliegue y a los administradores autorizados.
3. La emisión usa un contenedor sin red, una CA interna nueva y certificados de servidor distintos para cada nombre de Docker. La clave de firma reside en memoria temporal del contenedor. Se conservan el certificado de la CA, un almacén de confianza Java con las raíces públicas y las identidades individuales. El valor `changeit` del almacén público de confianza no protege claves privadas. Cada servicio recibe solo su propia identidad como montaje de lectura. Protegé el directorio padre, las claves deben poder leerse desde los procesos sin privilegios de los contenedores.
4. Para el túnel, coordiná el cambio de los dos destinos con el arranque de Caddy en la ventana de actualización. Configurá `https://caddy:443`, `originServerName=caddy`, `caPool=/run/ca.crt` y `noTLSVerify=false`. Conservá el Host original de cada dominio. Los ajustes se gestionan fuera del repositorio en los [parámetros de origen de Cloudflare](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/origin-parameters/). El montaje de la CA en el conector está en [Compose de producción](../../deploy/compose.production.yml). En VPS sin túnel, Caddy mantiene la emisión pública automática.
5. Usá el flujo de despliegue del proyecto. La [validación previa](../../deploy/scripts/check-tls.sh) comprueba la cadena, los nombres, las claves y la vigencia de los certificados antes de actualizar. Para operaciones manuales conservá la misma lista de archivos y variables de `deploy.sh`. Una ejecución de Compose con el archivo base aislado puede perder las protecciones del perfil.
6. El plazo de los certificados de servicio es de 180 días. Renovar antes de los últimos siete días. Generá un conjunto completo en un directorio privado nuevo, por ejemplo `bash scripts/provision-tls.sh ./tls-next`. Cambiá `IW_TLS_DIR` y recreá los servicios y el conector en una ventana coordinada. Verificá el acceso y las pruebas de humo. Ante una incidencia de confianza, restaurá el conjunto anterior completo si sigue vigente y recreá los servicios. No se debe desactivar la verificación.

## 2. Canales

**[SPEC]**
| Tramo | Protección |
|---|---|
| Caddy a web y Keycloak | HTTPS con la CA interna. Web acepta TLS en 3443. El [adaptador de Node](../../deploy/scripts/web-tls.cjs) conecta a Next en el mismo proceso mediante loopback en 3000. El puerto HTTP de Keycloak está deshabilitado. |
| Web, gateway, servicios y simuladores | HTTPS y descubrimiento seguro. Eureka anuncia el puerto seguro y deshabilita el no seguro. La aplicación de consultas y el servicio de transferencias usan destinos HTTPS. Los simuladores protegen también los puertos de administración. |
| PostgreSQL | El servidor exige TLS en TCP y rechaza conexiones sin cifrar. Los clientes JDBC usan [verify-full](https://jdbc.postgresql.org/documentation/ssl/) con la CA interna. El socket local sirve para la inicialización y las consultas administrativas desde el contenedor. |
| Kafka y Redis | SSL en Kafka general y SASL_SSL en el [broker privado](../../deploy/compose.transfer-kafka.yml), incluidos sus controladores. Se conservan las ACL de los tópicos privados. Redis escucha solo por TLS y el gateway usa un cliente con TLS. |

**[NOTE]**
Se utiliza autenticación del servidor. El cifrado no sustituye la autorización de negocio, los permisos SQL ni la protección de los secretos del host. La autenticación mutua general y la renovación automática de certificados quedan como mejoras.

## 3. Reproducción

**[SPEC]**
Desde la raíz y con Docker disponible, ejecutá cada orden después de terminar la anterior.

```powershell
pwsh -NoProfile -File scripts/transfer/test-compose.ps1
pwsh -NoProfile -File scripts/transfer/verify.ps1 -Scenario All -AuditEvidence
```

El ensayo instala una CA solo en sus procesos temporales. Chromium acepta los dos certificados efímeros identificados por sus claves públicas. El [control independiente de Node](../../scripts/transfer/check-transport.cjs) comprueba la cadena y los nombres sin excepciones, el rechazo de HTTP, el nombre incorrecto y una CA desconocida. El verificador mide las conexiones de las bases y comprueba el rechazo explícito de PostgreSQL sin TLS. El navegador de laboratorio usa puertos de loopback. Las dos rutas de Caddy se comprueban aparte desde la red del laboratorio.

**[?]**
En destino quedan por verificar los ajustes efectivos del túnel, los certificados públicos, las rutas autenticadas y las conexiones reales de las bases. Conservar evidencia agregada sin tokens, identificadores de usuario ni claves.

## 4. Historial de cambios

**[NOTE]**
- 1.0.0 · Transporte interno, procedimiento de renovación y prueba integral.
