# Prompt · Implementar una pantalla

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que desarrollemos [pantalla o flujo] en [ruta] desde la rama [rama]. El recorrido que tiene que funcionar es [acción inicial, estados a comprobar y resultado esperado].

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen` y contrastá [página, marcos o componentes]. Revisá lo que ya está hecho antes de cambiarlo. Para ubicar [requisito o criterio], consultá los capítulos 3 y 4 del TFM de Interwallets (documento interno del equipo).

La pantalla es para [audiencia] y esta entrega incluye [alcance concreto]. Usá MSW si hay consultas. Es obligatorio usar Tailwind v4, shadcn con Base UI y Playwright CLI. Respetá el diseño y comprobá [cuatro tamaños y casos críticos]. Guardá los artefactos de prueba fuera del repositorio. Solo web y [cambio en Pencil si corresponde], sin backend, archivos de pruebas, commits ni push. Preguntame lo necesario si falta definir una regla del flujo.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Implementar una pantalla.
