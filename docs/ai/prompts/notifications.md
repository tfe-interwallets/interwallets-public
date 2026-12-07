# Prompt · Notificaciones

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que implementemos o ajustemos el panel de Notificaciones desde la campana del layout privado, con avisos sintéticos y sus estados de lectura.

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen` en Notificaciones y Componentes. Revisá el panel actual antes de editarlo. Reutilizá los componentes de shadcn con Base UI y la misma sesión de prueba. La vista de referencia abre un panel anclado en escritorio, laptop y tablet, y un drawer inferior en móvil.

El panel es para personas que ya ingresaron. Verificá el indicador de sin leer, la acción de marcar el aviso como leído, los destinos disponibles y la variante sin avisos cuando corresponda. Comprobá Escape, clic fuera, retorno del foco y cierre al cambiar de ruta. Limitá los cambios a la demo aprobada. El alcance futuro del panel sigue sujeto a validación del equipo. Verificá el recorrido con Playwright CLI en los cuatro tamaños de Pencil y guardá las capturas fuera del repositorio. Solo web, sin cambios de backend, sin archivos de pruebas, sin commits ni push.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Notificaciones.
