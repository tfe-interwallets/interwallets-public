# Agentes y skills
**Version 1.0.0** · InterWallets · 2026-11-28

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Instrucciones del proyecto

**[SPEC]**
- Codex usa [AGENTS.md](../../AGENTS.md) como entrada a las reglas del proyecto.
- Claude Code carga esas mismas reglas a través de [CLAUDE.md](../../CLAUDE.md).

## 2. Restaurar las skills

**[SPEC]**
Ejecutá este comando desde la raíz del repositorio.
```powershell
npx skills install --frozen-lockfile --agent codex claude-code
```

**[SPEC]**
- Codex lee las skills restauradas en `.agents/skills/`.
- Claude Code lee los enlaces generados en `.claude/skills/`.
- Versioná `skills-lock.json`. Las copias y los enlaces regenerables quedan ignorados por Git.
- `--frozen-lockfile` comprueba el contenido contra el lockfile y devuelve un error si alguna skill difiere.

**[NOTE]**
El comando con solo `--agent claude-code` también restaura `.agents/skills/` y genera los enlaces de Claude Code. Se probaron ambas variantes con Skills CLI 1.9.1. La selección explícita deja documentados los dos agentes que usa el equipo.

## 3. Skills propias

**[SPEC]**
- Guardá cada skill propia en un directorio con su `SKILL.md`.
- Agregá una excepción como `!/.agents/skills/<nombre>/` debajo de la regla que ignora las skills externas en `.gitignore`.

## 4. Historial de cambios

**[NOTE]**
- 1.0.0 · Formato HADS y restauración verificada para Codex y Claude Code.
