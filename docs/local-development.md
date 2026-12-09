# Desarrollo local
**Version 1.1.0** · InterWallets · 2026-11-28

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
| `QUERIES_PORT` | Servicio `ms-queries` | `8081` |

Editá esos valores si los puertos están ocupados. Git ignora el archivo `.env` local.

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

Abrí otra terminal para Spring Boot.

```text
pnpm dev:queries
```

Presioná `Ctrl+C` en cada terminal para detener su aplicación.

**[NOTE]**
Nx lee el `.env` de la raíz. Next.js recibe `PORT` a partir de `WEB_PORT` y Spring Boot lee `QUERIES_PORT`. Si ejecutás el Gradle Wrapper directamente, definí `QUERIES_PORT` en esa terminal.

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
Usá Docker con contenedores Linux y el plugin de Compose. La primera compilación descarga las imágenes base y las dependencias.

```text
docker info
docker compose version
docker compose config --quiet
docker compose up --build --wait
docker compose ps
```

| Comando | Uso |
| --- | --- |
| `docker compose logs -f` | Seguir los logs de ambos servicios |
| `docker compose logs --tail 100 ms-queries` | Ver los últimos mensajes de Spring Boot |
| `docker compose up --build --wait` | Reconstruir después de editar el código y esperar los chequeos de salud |
| `docker compose down` | Detener y retirar los contenedores y la red de Compose |

**[NOTE]**
Compose inicia las versiones compiladas. Los puertos dentro de los contenedores son `3000` y `8081`. El `.env` define los puertos publicados en `127.0.0.1`. El compose del backend usa el proyecto `interwallets-backend` para no colisionar con el compose raíz.

## 5. Verificar el arranque

**[SPEC]**
Accedé a estas direcciones con los puertos predeterminados. Si los cambiaste en `.env`, ajustá la URL.

| Servicio | Dirección | Resultado esperado |
| --- | --- | --- |
| `web` | [http://localhost:3000](http://localhost:3000) | Página de InterWallets |
| `ms-queries` | [http://localhost:8081/actuator/health](http://localhost:8081/actuator/health) | `{"status":"UP"}` |
| `eureka-server` | [http://localhost:8761](http://localhost:8761) | Consola de Eureka |
| `api-gateway` | [http://localhost:8080](http://localhost:8080) | Respuesta del gateway |

## 6. Historial de cambios

**[NOTE]**
- 1.1.0 · Arranque del backend integrado con Nx y los atajos de pnpm.
- 1.0.0 · Requisitos y comandos para iniciar, verificar y detener el proyecto.
