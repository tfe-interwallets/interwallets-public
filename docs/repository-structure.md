# Estructura del repositorio
**Version 1.3.0** · InterWallets · 2026-12-06

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Árbol principal

**[SPEC]**
```text
interwallets/
├── .github/              # Instrucciones para GitHub Copilot
├── apps/
│   ├── web/              # Interfaz Next.js
│   └── ms-queries/       # Servicio de consultas en Spring Boot
├── design/               # Diseño editable en Pencil
├── docs/                 # Guías del equipo
└── gradle/wrapper/        # Archivos auxiliares del Gradle Wrapper
```

El [README](../README.md) reúne los comandos y enlaza las guías del equipo.

## 2. Configuración por propósito

**[SPEC]**
| Propósito | Archivos a consultar |
| --- | --- |
| Node.js, pnpm y Nx | `.nvmrc` fija la versión de Node.js. `package.json`, `pnpm-workspace.yaml`, `pnpm-lock.yaml` y `nx.json` definen las dependencias, los proyectos y las tareas del monorepo. |
| Java y Gradle | `settings.gradle.kts` registra el módulo Java y `build.gradle.kts` define la configuración compartida. `gradlew` y `gradlew.bat` ejecutan la versión fijada en `gradle/wrapper/`. Cada servicio tiene su propio `build.gradle.kts`. |
| Calidad de la web | `apps/web/` reúne las configuraciones de ESLint, Prettier y TypeScript. |
| Docker y entorno local | `compose.yml` coordina las aplicaciones y `.env.template` documenta las variables locales. Cada `Dockerfile` define cómo se construye su aplicación y `.dockerignore` limita los archivos enviados a Docker. |
| Agentes de IA | `AGENTS.md`, `CLAUDE.md` y `.github/copilot-instructions.md` contienen las instrucciones. `skills-lock.json` fija las skills que se pueden restaurar. [Guía de agentes](ai/README.md) |
| Git | `.gitignore` enumera los archivos excluidos y `.gitattributes` define cómo trata Git los saltos de línea y los archivos binarios. [Flujo de Git](git-workflow.md) |

## 3. Diseño en Pencil

**[SPEC]**
| Ubicación | Contenido |
| --- | --- |
| `design/interwallets.pen` | Archivo editable de marca, componentes y pantallas de InterWallets. |
| `design/proto/` | Archivos de prototipos separados del documento principal. |
| `design/assets/brand/` | Recursos de identidad visual. |
| `design/assets/illustrations/` | Ilustraciones SVG de la interfaz, con variantes para claro y oscuro. |

Versioná los recursos junto con los archivos de Pencil que los usan y conservá sus rutas relativas. [Archivos de Pencil y Git](https://docs.pencil.dev/core-concepts/pen-files#working-with-git)

## 4. Archivos locales y generados

**[SPEC]**
Git excluye las variables locales (`.env`), las dependencias (`node_modules/`), las cachés (`.nx/`, `.gradle/`), las salidas de compilación (`.next/`, `build/`) y las skills externas restauradas para los agentes. Consultá [`.gitignore`](../.gitignore) para ver los patrones completos.

## 5. Historial de cambios

**[NOTE]**
- 1.3.0 · Ubicación del documento principal y de los recursos de diseño.
- 1.2.0 · Carpetas para vistas, bibliotecas y recursos de Pencil.
- 1.1.0 · Mapa simplificado del repositorio, configuración agrupada y ubicación oficial del diseño en Pencil.
- 1.0.0 · Inventario inicial del repositorio.
