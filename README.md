# InterWallets
**Version 1.0.0** · InterWallets · 2026-11-28

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Aplicaciones

**[SPEC]**
InterWallets es el monorepo del prototipo académico de integración de billeteras virtuales. Los ejecutables viven en `apps/`.

| Aplicación | Base inicial |
| --- | --- |
| `web` | Next.js con App Router y TypeScript |
| `ms-queries` | Spring Boot con Java 25 y un endpoint de salud local |

## 2. Requisitos

**[SPEC]**
- Node.js 24 y pnpm 10.33.3. La configuración también admite Node.js 26.
- JDK 25 disponible mediante `JAVA_HOME` o en el `PATH`.
- Acceso a los registros de dependencias en la primera instalación. El Wrapper descarga la versión de Gradle fijada en el repositorio.

## 3. Arranque local

**[SPEC]**
1. Ejecutá `pnpm install --frozen-lockfile` para instalar las versiones del lockfile.
2. Ejecutá `pnpm exec nx show projects` para comprobar que Nx descubre `web` y `:ms-queries`.
3. Ejecutá `pnpm build` para compilar el monorepo y `pnpm typecheck` para comprobar los tipos de la web.
4. Levantá la web con `pnpm exec nx dev web`. El servicio Java se inicia con `./gradlew :ms-queries:bootRun` o `.\gradlew.bat :ms-queries:bootRun` en Windows.
5. Accedé a la web en `http://localhost:3000` y comprobá la salud del servicio Java en `http://localhost:8081/actuator/health`.

**[NOTE]**
Nx coordina las tareas en local. pnpm administra los paquetes JavaScript y Gradle construye los proyectos Java. El prefijo `:` identifica la ruta de un módulo en Gradle.

## 4. Documentación del equipo

**[SPEC]**
- Consultá la [guía de agentes y skills](docs/ai/README.md) para preparar Codex y Claude Code.
- Consultá el [flujo de Git](docs/git-workflow.md) para integrar y promover funcionalidades.

## 5. Historial de cambios

**[NOTE]**
- 1.0.0 · Reorganización en HADS del arranque local y las guías del equipo.
