# Instrucciones para agentes
**Version 1.0.0** · InterWallets · 2026-11-28

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Convenciones del repositorio

**[SPEC]**
- Usá nombres en inglés para archivos y carpetas. Escribí la documentación Markdown en español y organizala en HADS.
- Ejecutá los comandos desde la raíz con el pnpm fijado en `package.json` y el Gradle Wrapper.
- Registrá los módulos Java en `settings.gradle.kts` y los paquetes JavaScript en `pnpm-workspace.yaml`.
- Conservá alineados contratos, ejemplos y consumidores cuando cambie una interfaz.
- Usá datos sintéticos y mantené credenciales y tokens fuera de los archivos versionados.

## 2. Verificación y trabajo en equipo

**[SPEC]**
- Verificá los cambios con los comandos del [README](README.md).
- Consultá el [flujo de Git](docs/git-workflow.md) para integrar y promover cambios.
- Consultá la [guía de agentes](docs/ai/README.md) para restaurar las skills de Codex y Claude Code.

## 3. Historial de cambios

**[NOTE]**
- 1.0.0 · Ajuste de las instrucciones comunes al formato HADS.
