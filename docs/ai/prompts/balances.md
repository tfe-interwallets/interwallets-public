# Prompt · Saldos

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Prompt

**[SPEC]**
Copiá el bloque completo en el chat.

```text
Necesito que implementemos o completemos `/balances` para consultar el saldo consolidado y el desglose por billetera, desde la carga inicial hasta la actualización completa.

Leé `PRODUCT.md`, las guías pertinentes en `docs/` y `docs/ai/prompts/web-guidelines.md`. Usá el MCP de Pencil para abrir `design/interwallets.pen` en Saldos. Usá el layout privado y MSW para mostrar carga inicial, consulta parcial, actualización y consulta completa. La demo empieza con Sauce y Junco por $92.800,00. Ceibo figura como «Desconocido» hasta que su respuesta lleva el total a $125.400,00.

La pantalla es para personas que quieren saber qué importes integran el total y qué tan reciente es la consulta. Mostrá la cobertura y la hora, conservá el último saldo al actualizar y distinguí un saldo desconocido de un cero. Respetá las tarjetas sin bordes ni sombras y los avisos sin botón. Si usás el contador de Motion, mantené el importe final inmediato con movimiento reducido. Probá la recuperación y una segunda actualización para confirmar que el aviso de incorporación de Ceibo aparece una sola vez por transición de parcial a completo. Verificá el recorrido con Playwright CLI en los cuatro tamaños de Pencil y guardá las capturas fuera del repositorio. Solo web, sin cambios de backend, sin archivos de pruebas, sin commits ni push.
```

## Historial de cambios

**[NOTE]**
1.0.0 · Prompt inicial para Saldos.
