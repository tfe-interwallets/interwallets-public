# Prompt · Acceso

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que implementemos o completemos Acceso en `/login`, con el inicio de sesión simulado y la llegada a `/balances` al ingresar correctamente.

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen` en Acceso y Componentes. Usá la paleta clara, los recursos y los componentes reales del proyecto. Es obligatorio usar Swiper en el carrusel y MSW para el ingreso. Tomá los escenarios de `docs/temporal/access-test-accounts.md` como referencia.

El flujo es para participantes del TFM con cuentas de prueba. Verificá que `/` lleve a `/login`, que los campos tengan el foco diseñado y que el botón muestre carga. Usá toasts para credenciales incorrectas y servicio no disponible. Conservá el campo de contraseña con su placeholder de asteriscos cuando falle. Probá el ingreso al primer intento, el error de credenciales y el reintento tras una caída. Verificá el recorrido con Playwright CLI en los cuatro tamaños de Pencil y guardá las capturas fuera del repositorio. Solo web, sin cambios de backend, sin archivos de pruebas, sin commits ni push.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Acceso.
