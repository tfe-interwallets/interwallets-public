# Flujo de trabajo en Git
**Version 2.1.0** · InterWallets · 2026-11-28

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Ramas y destinos

**[SPEC]**
InterWallets usa **GitHub Flow** con `main` como única rama permanente.

| Rama | Propósito |
| --- | --- |
| `main` | Línea estable que recibe los cambios aprobados y las etiquetas de las versiones evaluadas. |
| `<prefix>/<task>` | Rama de trabajo de corta duración que parte de `main` y se integra mediante un pull request (PR) a `main`. |

[Ver el tablero público en Excalidraw](https://link.excalidraw.com/l/7sdZmcyX646/8tFBXJRqGA7)

### Nombres de ramas de trabajo

**[SPEC]**
Usá `<prefix>/<task>` con una descripción breve en inglés. Elegí el prefijo según el propósito principal de la tarea.

| Prefijo | Uso | Ejemplo |
| --- | --- | --- |
| `feature/` | Funcionalidad nueva | `feature/query-balances` |
| `fix/` | Corrección de un comportamiento incorrecto | `fix/partial-balance-status` |
| `refactor/` | Cambio en la estructura del código con el mismo comportamiento | `refactor/provider-adapters` |
| `design/` | Diseño de interfaz, prototipo o ajuste visual | `design/wallet-overview` |
| `docs/` | Documentación del proyecto | `docs/provider-contract` |
| `test/` | Pruebas o escenarios de verificación | `test/provider-timeout` |
| `chore/` | Mantenimiento de herramientas o configuración | `chore/update-build-tools` |

**[NOTE]**
El prefijo ayuda a identificar la tarea. Elegí el tipo del Conventional Commit del squash según el cambio que se integra a `main`.

## 2. Integrar una tarea

**[SPEC]**
1. Creá `<prefix>/<task>` desde `main` actualizada.
2. Abrí un PR a `main` y pedí revisión. Comprobá el resultado de combinar la rama con `main` mediante `pnpm typecheck`, `pnpm build` y las pruebas del cambio.
3. Si `main` avanzó y hay un conflicto, actualizá la rama de trabajo, resolvé el conflicto y repetí las comprobaciones del PR.
4. Integrá el PR aprobado con **squash merge** y usá un mensaje Conventional Commit. Cerrá la rama de trabajo después de integrar.

## 3. Etiquetar la versión evaluada

**[SPEC]**
- Creá una etiqueta sobre el commit de `main` que se evaluó, por ejemplo `v0.1.0`.
- Si una entrega necesita una corrección mientras `main` avanza, creá una rama temporal `release/<milestone>` desde su etiqueta. Integrá la corrección también en `main` cuando corresponda y cerrá la rama al terminar.

## 4. Ejemplo de historial

**[NOTE]**
Los PR de A y B se integran en `main` mediante squash. El gráfico representa esas integraciones con los commits nuevos `Squash A` y `Squash B`. La etiqueta `v0.1.0` marca el commit evaluado.

```mermaid
gitGraph LR:
    commit id: "Base"
    branch feature/a order: 1
    commit id: "Trabajo A"
    checkout main
    commit id: "Squash A"
    branch feature/b order: 2
    commit id: "Trabajo B"
    checkout main
    commit id: "Squash B" tag: "v0.1.0"
```

## 5. Historial de cambios

**[NOTE]**
- 2.1.0 · Ejemplos de nombres de ramas según el propósito de la tarea.
- 2.0.0 · Adopción de GitHub Flow con una rama permanente, un PR por tarea e integración mediante squash.
- 1.0.0 · Formato HADS para el flujo inicial de promoción por ramas de funcionalidad.
