# Prompt · Revisar una pantalla

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que revisemos [pantalla o flujo] en [rama] antes del commit. Verificá [recorrido] y contrastá [estados o componentes] con Pencil.

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen`. Compará el diff contra `main`, incluidos los archivos nuevos y los cambios de Pencil si forman parte de la tarea. Aplicá las correcciones acordadas para esta pantalla a la revisión.

La revisión es para el equipo que va a integrar el cambio. Usá Playwright CLI para verificar los cuatro tamaños, el teclado y los casos de error relevantes. Guardá la evidencia fuera del repositorio y reportá los resultados del build, TypeScript, ESLint y Prettier de la web. Separá los problemas que bloquean el commit de los detalles menores. Corregí los problemas reproducibles que estén dentro del alcance de la pantalla. Preguntame si la solución exige cambiar una regla del producto. Sin archivos de pruebas, commits ni push.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Revisar una pantalla.
