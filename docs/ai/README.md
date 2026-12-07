# Agentes y skills
**Version 1.2.0** · InterWallets · 2026-11-30

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Instrucciones del proyecto

**[SPEC]**
- Codex usa [AGENTS.md](../../AGENTS.md) como entrada a las reglas del proyecto.
- Claude Code carga esas mismas reglas a través de [CLAUDE.md](../../CLAUDE.md).
- Para pedirle al agente que pruebe una pantalla en el navegador, seguí la [guía de Playwright CLI](playwright-cli.md).
- Para implementar o revisar una pantalla, copiá un prompt del [catálogo de prompts para la web](prompts/README.md).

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

## 3. Cuándo usar cada skill

**[SPEC]**
Consultá el [catálogo de skills](skills.md) para elegir una según la tarea y ver un ejemplo de uso en InterWallets.

## 4. Skills propias

**[SPEC]**
- Guardá cada skill propia en un directorio con su `SKILL.md`.
- Agregá una excepción como `!/.agents/skills/<nombre>/` debajo de la regla que ignora las skills externas en `.gitignore`.

## 5. Historial de cambios

**[NOTE]**
- 1.2.0 · Catálogo separado de la guía de instalación y organizado por tipo de tarea.
- 1.1.0 · Tabla de skills del proyecto con su utilidad y ejemplos de uso.
- 1.0.0 · Formato HADS y restauración verificada para Codex y Claude Code.
