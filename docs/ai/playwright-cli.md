# Probar la web con Playwright CLI

## 1. Instalar Playwright CLI

**[SPEC]** Con Node.js instalado, ejecutá estos comandos en una terminal. El primero instala la herramienta y el segundo muestra la versión. [Guía oficial de Microsoft](https://github.com/microsoft/playwright-cli#installation)

```shell
npm install -g @playwright/cli@latest
playwright-cli --version
```

## 2. Instalar la skill

**[SPEC]** La skill le enseña al agente a manejar el navegador. Ejecutá el comando del agente que uses. Si usás ambos, ejecutá los dos. La opción `--global` deja la skill disponible para tu usuario en todos tus proyectos.

**Codex**

```shell
playwright-cli install --skills=agents --global
```

**Claude Code**

```shell
playwright-cli install --skills=claude --global
```

## 3. Pedir una prueba

**[SPEC]** Desde la raíz del proyecto, ejecutá `pnpm dev:web` y dejá esa terminal abierta. Copiá este prompt en un chat de Codex o Claude Code y reemplazá los tres campos entre corchetes.

> Usá la skill `playwright-cli` para abrir [URL de la pantalla]. Realizá [acción o pasos a probar] y verificá que [resultado esperado]. Guardá las capturas y los registros fuera del repositorio, cerrá el navegador y contame qué observaste.
