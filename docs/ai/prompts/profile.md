# Prompt · Mi perfil

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que implementemos o completemos el menú de perfil y la ficha de consulta de la cuenta de prueba en `/profile`.

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen` en Mi perfil y en el menú de la cabecera. Reutilizá la sesión simulada, el avatar y el menú de shadcn con Base UI. La ficha muestra el nombre y el tipo de cuenta según Pencil.

La ficha es para participantes del TFM y es de solo lectura. Verificá el hover de las opciones habilitadas, el foco con teclado, el cierre del menú y que «Cerrar sesión» lleve a `/login`. Conservá «Guía rápida» con «Próximamente» cuando sus pantallas aún no estén listas. Verificá el recorrido con Playwright CLI en los cuatro tamaños de Pencil y guardá las capturas fuera del repositorio. Solo web, sin cambios de backend, sin archivos de pruebas, sin commits ni push.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Mi perfil.
