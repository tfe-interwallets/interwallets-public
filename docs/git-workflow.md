# Flujo de trabajo en Git
**Version 1.0.0** · InterWallets · 2026-11-28

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Ramas y destinos

**[SPEC]**
El repositorio usa **promoción por ramas de funcionalidad**. Cada cambio llega a la línea estable mediante una solicitud de integración propia.

| Rama | Propósito |
| --- | --- |
| `main` | Línea estable desde la que nacen las funcionalidades y se etiquetan las entregas. |
| `development` | Rama de integración para probar juntas las funcionalidades en curso. |
| `feature/<task>` | Rama temporal que contiene una funcionalidad y se integra por separado en cada destino. |

[Ver el tablero público en Excalidraw](https://link.excalidraw.com/l/7sdZmcyX646/8tFBXJRqGA7)

## 2. Integrar y promover una funcionalidad

**[SPEC]**
1. Creá `feature/<task>` desde la última versión de `main`.
2. Abrí una solicitud de integración a `development`. Revisá cómo convive el cambio con el resto del trabajo y usá un commit de fusión.
3. Abrí otra solicitud desde la misma rama a `main`. Revisá el alcance y verificá el resultado de combinar la funcionalidad con `main` usando `pnpm build`, `pnpm typecheck` y las pruebas del cambio.
4. Usá un commit de fusión en `main` y conservá la rama de funcionalidad hasta cerrar ambas solicitudes.
5. Etiquetá la versión evaluada sobre el commit correspondiente de `main`, por ejemplo `v0.1.0`.

**[NOTE]**
Mantener los commits originales en los dos destinos facilita reconocer el historial compartido.

## 3. Resolver conflictos

**[SPEC]**
- Si `main` avanzó y aparece un conflicto, incorporá la última versión de `main` en `feature/<task>`, resolvelo ahí y repetí las comprobaciones de la solicitud a `main`. Llevá los ajustes a `development` si corresponde.
- Si el conflicto es exclusivo de `development`, creá `integration/<task>` desde `development`, incorporá la funcionalidad ahí y probá el resultado. Usá esa rama para el destino de integración y conservá `feature/<task>` como origen de la promoción a `main`.

## 4. Ejemplo de historial

**[NOTE]**
A y B se integran en `development`. En esta entrega se promueve A a `main` y la etiqueta `v0.1.0` identifica su commit de fusión evaluado.

```mermaid
---
config:
---
gitGraph LR:
    commit id: "Base"
    branch development order: 1
    checkout main
    branch feature/a order: 2
    commit id: "Cambio A"
    checkout main
    branch feature/b order: 3
    commit id: "Cambio B"
    checkout development
    merge feature/a id: "Integrar A"
    merge feature/b id: "Integrar B"
    checkout main
    merge feature/a id: "Promover A" tag: "v0.1.0"
```

## 5. Inicialización local

**[SPEC]**
- Después del primer commit en `main`, ejecutá `git branch development main` para crear la rama local de integración.
- Si preparás ese commit desde Windows, `git add --chmod=+x gradlew` conserva el permiso de ejecución del Wrapper en Linux y macOS.

**[NOTE]**
En un checkout sin historial, Git muestra `main` como rama inicial.

## 6. Historial de cambios

**[NOTE]**
- 1.0.0 · Formato HADS y orden de ramas alineado con el tablero.
