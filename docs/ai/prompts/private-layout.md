# Prompt · Layout y navegación

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que trabajemos el layout compartido de las rutas privadas y la navegación principal, tomando `/balances` como pantalla de comprobación.

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen` en Saldos y Componentes. Reutilizá `apps/web/app/(private)/layout.tsx`, los componentes de shadcn con Base UI y la sesión simulada. Las rutas del menú son `/balances`, `/movements`, `/wallets` y `/transfers`.

La navegación es para personas que ya ingresaron al prototipo. Respetá el diseño horizontal en escritorio y laptop, y las variantes de tablet y móvil. Verificá la sección activa, el foco con teclado, el pie, el ancho máximo en pantallas grandes y el regreso a `/login` al cerrar sesión. Si una sección todavía está pendiente, conservá su ruta mínima. Verificá el recorrido con Playwright CLI en los cuatro tamaños de Pencil y guardá las capturas fuera del repositorio. Solo web, sin cambios de backend, sin archivos de pruebas, sin commits ni push.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Layout y navegación.
