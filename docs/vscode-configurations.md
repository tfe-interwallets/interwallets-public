# Configuración local de VS Code
**Version 1.0.0** · InterWallets · 2026-11-28

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` y `[BUG]` como referencia. Leé `[NOTE]` si necesitás contexto. Tratá `[?]` como información pendiente de verificar.

---

## 1. Extensiones recomendadas

**[SPEC]**
| Extensión | Para qué sirve |
| --- | --- |
| [Prettier](https://marketplace.visualstudio.com/items?itemName=esbenp.prettier-vscode) | Formatea código con las reglas del proyecto. |
| [ESLint](https://marketplace.visualstudio.com/items?itemName=dbaeumer.vscode-eslint) | Muestra errores y advertencias de lint en el editor. |
| [Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack) | Agrega navegación, depuración y soporte para Gradle. |
| [Container Tools](https://marketplace.visualstudio.com/items?itemName=ms-azuretools.vscode-containers) | Ayuda a editar archivos Docker y Compose y a inspeccionar contenedores. |

## 2. Ajustes locales del editor

**[SPEC]**
Git ignora `.vscode/`. Creá `.vscode/settings.json` en la raíz y copiá estos ajustes. Si ya tenés el archivo, incorporá las claves a tu configuración local.

```json
{
  "js/ts.tsdk.path": "apps/web/node_modules/typescript/lib",
  "js/ts.tsdk.promptToUseWorkspaceVersion": true,
  "prettier.requireConfig": true,
  "prettier.ignorePath": "apps/web/.prettierignore",
  "eslint.workingDirectories": ["./apps/web"],
  "[javascript]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  },
  "[javascriptreact]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  },
  "[typescript]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  },
  "[typescriptreact]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  },
  "[css]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  },
  "[json]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  },
  "[jsonc]": {
    "editor.defaultFormatter": "esbenp.prettier-vscode",
    "editor.formatOnSave": true
  }
}
```

Después de instalar las dependencias según la [guía de desarrollo local](local-development.md), abrí un archivo `.ts` o `.tsx`. Elegí **TypeScript: Select TypeScript Version** → **Use Workspace Version** para activar el SDK del proyecto. [TypeScript en VS Code](https://code.visualstudio.com/docs/typescript/typescript-transpiling#_using-the-workspace-version-of-typescript)

## 3. Historial de cambios

**[NOTE]**
- 1.0.0 · Extensiones recomendadas y ejemplos de configuración local de VS Code.
