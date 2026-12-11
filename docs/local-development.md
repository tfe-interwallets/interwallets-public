# Desarrollo local
**Version 1.5.0** · InterWallets · 2026-12-09

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Configurar el entorno

**[SPEC]**
Ejecutá los comandos desde la raíz del repositorio. Si todavía no tenés un `.env`, copiá [la plantilla](../.env.template).

En PowerShell, ejecutá este comando.

```powershell
Copy-Item .env.template .env
```

En Bash, ejecutá este comando.

```bash
cp .env.template .env
```

| Variable | Puerto en tu máquina | Valor predeterminado |
| --- | --- | --- |
| `WEB_PORT` | Interfaz web | `3000` |

Editá ese valor si el puerto está ocupado. Git ignora el archivo `.env` local.

## 2. Levantar el proyecto en terminales

**[SPEC]**
- Usá Node.js 24, pnpm 10.33.3 y JDK 25. El repositorio también admite Node.js 26.
- Asegurate de que el JDK esté en `JAVA_HOME` o en el `PATH`.
- La primera instalación necesita acceso a los registros de dependencias y a la distribución del Gradle Wrapper.

Verificá las versiones e instalá las dependencias.

```text
node --version
pnpm --version
java -version
pnpm install --frozen-lockfile
```

Comprobá que Nx reconozca las aplicaciones y los módulos Gradle.

```text
pnpm exec nx show projects
```

Abrí una terminal para Next.js.

```text
pnpm dev:web
```

Con la web en marcha, podés probar el ingreso y los errores simulados desde el navegador. [Cuentas temporales de Acceso](temporal/access-test-accounts.md) · [Pruebas con Playwright CLI y agentes](ai/playwright-cli.md)

Presioná `Ctrl+C` para detener la aplicación.

**[NOTE]**
Nx lee el `.env` de la raíz. Next.js recibe `PORT` a partir de `WEB_PORT`.

## 3. Levantar el backend

**[SPEC]**
El backend de `apps/backend` usa el Gradle Wrapper de la raíz. Primero levantá la infraestructura y Eureka; después, cada servicio en su propia terminal.

```text
cd apps/backend
Copy-Item .env.example .env
docker compose up -d postgres keycloak kafka redis eureka-server
```

Volvé a la raíz y arrancá los servicios con los atajos de pnpm.

```text
pnpm dev:consent
pnpm dev:query
pnpm dev:transfer
pnpm dev:integration
pnpm dev:audit
pnpm dev:sim-a
pnpm dev:sim-b
pnpm dev:sim-c
pnpm dev:gateway
```

También podés ejecutar cualquier módulo directamente con Nx o Gradle.

```text
pnpm exec nx bootRun :backend:consent-service
.\gradlew.bat :backend:consent-service:bootRun
```

La arquitectura, los puertos, la seguridad y los tests del backend están documentados en [apps/backend/README.md](../apps/backend/README.md).

## 4. Levantar el proyecto con Docker Compose

**[SPEC]**
Usá Docker con contenedores Linux y el plugin de Compose. La primera compilación descarga las imágenes base y compila todos los servicios Java; tarda varios minutos.

El compose raíz levanta el sistema completo: infraestructura (PostgreSQL, Keycloak, Kafka, Redis), `eureka-server`, `api-gateway`, los servicios de negocio y la web.

```text
docker info
docker compose version
docker compose config --quiet
docker compose up --build --wait
docker compose ps
```

Los simuladores `sim-a`, `sim-b` y `sim-c` son opcionales y están en el perfil `sims`. Para incluirlos, usá este comando.

```text
docker compose --profile sims up --build --wait
```

| Comando | Uso |
| --- | --- |
| `docker compose logs -f <servicio>` | Seguir los logs de un servicio, por ejemplo `api-gateway` o `web` |
| `docker compose up --build --wait` | Reconstruir después de editar el código y esperar los chequeos de salud |
| `docker compose down` | Detener y retirar los contenedores y la red de Compose |

**[NOTE]**
Compose inicia las versiones compiladas. Dentro de la red de Compose, cada servicio se alcanza por su nombre (`postgres`, `keycloak`, `eureka-server`, `api-gateway`). Los puertos publicados están en `127.0.0.1`; el `.env` puede cambiarlos.

**Keycloak necesita un nombre de host único.** Los contenedores y el navegador deben usar la misma URL del issuer (`http://keycloak:8180/realms/interwallets`); si no, Auth.js rechaza el callback con `unexpected "iss"`. Por eso, una sola vez, agregá esta línea al archivo `hosts` de Windows (`C:\Windows\System32\drivers\etc\hosts`), desde PowerShell como administrador:

```powershell
Add-Content -Path C:\Windows\System32\drivers\etc\hosts -Value "127.0.0.1 keycloak"
```

Si corrés la web con `pnpm dev:web` y el backend con Compose, usá el mismo issuer en `apps/web/.env.local` (`AUTH_KEYCLOAK_ISSUER=http://keycloak:8180/realms/interwallets`, como en el ejemplo).

Keycloak importa el realm solo si todavía no existe en PostgreSQL. Si cambiás `realm-interwallets.json` o las URLs públicas, reiniciá la base de Keycloak (por ejemplo, `docker compose down -v`, que borra todas las bases locales) o ajustá el cliente desde la consola de administración.

**Despliegue en un VPS.** Las URLs públicas salen de variables de entorno; definilas en el `.env` del servidor:

| Variable | Valor local por defecto | Valor en el VPS |
| --- | --- | --- |
| `KEYCLOAK_PUBLIC_URL` | `http://keycloak:8180` | `https://auth.<dominio>` |
| `WEB_PUBLIC_URL` | `http://localhost:3000` | `https://<dominio>` |

Los contenedores resuelven el dominio público por DNS, así que en el VPS no hace falta tocar `hosts`. El proxy inverso debe enviar las cabeceras `X-Forwarded-*`; Keycloak (`KC_PROXY_HEADERS=xforwarded`) y Auth.js (`AUTH_TRUST_HOST=true`) las usan.

## 5. Verificar el arranque

**[SPEC]**
Accedé a estas direcciones con los puertos predeterminados. Si los cambiaste en `.env`, ajustá la URL.

| Servicio | Dirección | Resultado esperado |
| --- | --- | --- |
| `web` | [http://localhost:3000](http://localhost:3000) | Página de InterWallets |
| `query-service` | [http://localhost:8085/actuator/health](http://localhost:8085/actuator/health) | `{"status":"UP"}` |
| `eureka-server` | [http://localhost:8761](http://localhost:8761) | Consola de Eureka |
| `api-gateway` | [http://localhost:8080](http://localhost:8080) | Respuesta del gateway |

## 6. Historial de cambios

**[NOTE]**
- 1.5.0 · Las URLs públicas de Keycloak y la web se configuran con `KEYCLOAK_PUBLIC_URL` y `WEB_PUBLIC_URL`; el realm toma las URIs de redirección de `INTERWALLETS_WEB_URL`. Notas para el VPS.
- 1.4.0 · Keycloak usa un único issuer, `http://keycloak:8180`, para navegador y contenedores; requiere la línea `127.0.0.1 keycloak` en el archivo hosts. Se elimina `AUTH_KEYCLOAK_PUBLIC_ISSUER`.
- 1.3.0 · El compose raíz incluye la infraestructura, los servicios del backend y la web; los simuladores van en el perfil `sims`.
- 1.2.0 · Eliminado `ms-queries`: se quitaron `QUERIES_PORT`, el arranque de Spring Boot y su verificación; la verificación usa `query-service`.
- 1.1.0 · Arranque del backend integrado con Nx y los atajos de pnpm.
- 1.0.0 · Requisitos y comandos para iniciar, verificar y detener el proyecto.
