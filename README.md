# InterWallets
**Version 1.8.0** · InterWallets · 2026-12-22

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Aplicaciones

**[SPEC]**
InterWallets es el monorepo del prototipo académico de integración de billeteras virtuales. Los ejecutables viven en `apps/` y Nx los descubre desde la configuración raíz.

Las evidencias de seguridad de OE4 están en [docs/results/oe4](docs/results/oe4/).

| Aplicación | Base inicial |
| --- | --- |
| `web` | Next.js con App Router y TypeScript |
| `backend` | Plataforma de microservicios Spring Boot: `eureka-server`, `api-gateway`, `consent-service`, `query-service`, `transfer-service`, `integration-service`, `audit-service` y los simuladores `sim-a`, `sim-b` y `sim-c` |

El detalle de los servicios del backend está en la [guía del backend](apps/backend/README.md).

## 2. Arranque local

**[SPEC]**
Consultá la [guía de desarrollo local](docs/local-development.md) para configurar `.env`, iniciar las aplicaciones en terminales separadas o con Docker Compose y verificar el arranque.

## 3. Verificación local

**[SPEC]**
```text
pnpm exec nx show projects
pnpm lint
pnpm format:check
pnpm typecheck
pnpm build
```

- `pnpm exec nx show projects` lista los proyectos del monorepo, incluidos los módulos Gradle de `apps/backend`.
- `pnpm lint` ejecuta ESLint para Next.js y TypeScript.
- `pnpm format:check` comprueba el formato de la web. `pnpm format` aplica Prettier.
- `pnpm build` ejecuta la tarea `build` de todos los proyectos, incluidos `bootJar` y los tests de los servicios Java.

## 4. Documentación del equipo

**[SPEC]**
- Consultá la [estructura del repositorio](docs/repository-structure.md) para ubicar archivos, carpetas y el diseño de Pencil.
- Consultá la [guía de VS Code](docs/vscode-configurations.md) para configurar el editor e instalar las extensiones recomendadas.
- Consultá la [guía de agentes y skills](docs/ai/README.md) para preparar Codex y Claude Code.
- Consultá el [flujo de Git](docs/git-workflow.md) para integrar y promover funcionalidades.
- Consultá [cómo se publica el código](docs/public-mirror.md) para leer la copia pública del repositorio.

## 5. Escaneo de secretos

**[SPEC]**
El workflow `Secret scan` ejecuta Gitleaks en cada pull request, en pushes a `main`, `master`
y `develop`, manualmente y semanalmente. Descarga el historial Git completo y falla si detecta
un secreto. Los resultados no se adjuntan como artefactos ni se publican en comentarios.

Los valores de `.env.example` y otros archivos de ejemplo son datos sintéticos para desarrollo;
no reutilices esos valores fuera de entornos locales. Si el escaneo encuentra una credencial real,
revócala y rótala; quitarla del último commit no la elimina del historial.

## 6. Historial de cambios

**[NOTE]**
- 1.8.0 · Guía de continuidad de OE4.
- 1.7.0 · Escaneo de secretos del repositorio e historial en GitHub Actions.
- 1.6.0 · Backend Gradle integrado en `apps/backend`, registrado en el build raíz y descubierto por Nx.
- 1.5.0 · Guía de extensiones y configuración de VS Code.
- 1.4.0 · Guía de estructura del repositorio y ubicación del diseño en Pencil.
- 1.3.0 · Guía de desarrollo local para terminales y Docker Compose.
- 1.2.0 · Configuración de entorno compartida por el arranque en terminales y Compose.
- 1.1.0 · Arranque mediante terminales y Compose, y comandos de verificación.
- 1.0.0 · Reorganización en HADS del arranque local y las guías del equipo.
