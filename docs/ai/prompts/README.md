# Prompts para la web de Interwallets

**Version 1.0.0** · InterWallets · 2026-12-07

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` antes de usar este documento. Consultá los bloques `[NOTE]` para ver el contexto o el historial.

---

## 1. Cómo usarlos

**[SPEC]**
Cada prompt se puede usar en Codex o Claude Code.

1. Abrí en Codex o Claude Code el repositorio de Interwallets.
2. Copiá el bloque del prompt que corresponda. Reemplazá los campos entre corchetes si elegiste la plantilla general.
3. El agente debe leer las reglas comunes y verificar qué trabajo ya existe antes de editar. [Reglas comunes](web-guidelines.md)

**[NOTE]**
Los prompts empiezan con «Necesito», siguen con el contexto y cierran con los límites y la audiencia. Si el flujo ya existe, usá su prompt para continuar o contrastar el comportamiento actual, y especificá qué parte querés cambiar.

## 2. Prompts disponibles

**[SPEC]**
Cada fila enlaza al bloque que podés copiar.

| Si necesitás trabajar en…      | Prompt preparado                                | Qué cubre                                                                 |
| ------------------------------ | ----------------------------------------------- | ------------------------------------------------------------------------- |
| Una pantalla o un ajuste nuevo | [Implementar una pantalla](implement-screen.md) | Plantilla para definir ruta, escenario y criterio de cierre.              |
| Acceso                         | [Acceso](access.md)                             | Inicio de sesión, errores, carrusel y llegada a Saldos.                   |
| Layout privado                 | [Layout y navegación](private-layout.md)        | Navegación adaptable, sección activa, sesión simulada y cierre de sesión. |
| Saldos                         | [Saldos](balances.md)                           | Carga inicial, cobertura parcial, actualización completa y desglose.      |
| Notificaciones                 | [Notificaciones](notifications.md)              | Panel adaptable, lectura y navegación desde avisos.                       |
| Perfil                         | [Mi perfil](profile.md)                         | Menú y ficha de la cuenta de prueba.                                      |
| Una pantalla ya implementada   | [Revisar una pantalla](review-screen.md)        | Comparar con Pencil y verificar antes de un commit.                       |

## Historial de cambios

**[NOTE]**
1.0.0 · Primer catálogo de prompts para desarrollar y verificar la web.
