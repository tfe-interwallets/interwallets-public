# OE4 · Content Security Policy de la web
**Version 1.0.0** · InterWallets · 22/12/2026 (Argentina)

Ver la [política y su operación](../../../implementation/content-security-policy.md).

---

## AI READING INSTRUCTION

Leé `[SPEC]` para los resultados del ensayo, `[NOTE]` para el alcance y `[?]` para lo que falta comprobar.

---

## 1. Alcance y resultado

**[SPEC]**
Rama `fix/web-csp` sobre main 7a82a89 (primera versión publicada como 36d9392). Web compilada con `next build` y servida con `next start` en local. Keycloak se sustituyó por un servidor que solo publica el documento de descubrimiento OIDC, con datos sintéticos. Navegador: Chrome sin interfaz controlado por CDP.

| Comprobación | Resultado |
|---|---|
| Rutas de la compilación | Todas las páginas dinámicas, con Proxy activo |
| HTML de `/login` | 14 scripts, todos con el nonce de la cabecera |
| HTML de la 404 (`/robots.txt`) | 11 scripts con nonce. Sin la 404 propia, Chrome bloqueaba el `<style>` de Next.js |
| Nonce | Distinto en cada petición |
| Violaciones en Chrome | Ninguna en `/login`, la 404, `/api/auth/error` y `/api/auth/signout` |
| Manejador `onclick` y `eval` inyectados | Bloqueados en las cuatro páginas |
| Acceso | El botón de acceso llega al endpoint `authorize` del proveedor sin violaciones de `form-action` |
| Control negativo | La misma comprobación sobre main sin la política falla: sin cabecera y con el código inyectado ejecutado |
| Pruebas | 187 pruebas web, `tsc` y lint sin errores |
| DAST en CI ([run 51238367503](https://github.com/tfe-interwallets/interwallets/actions/runs/51238367503), 36d9392) | 10038 desaparece del informe Web y no aparece 10055. El trabajo falla solo por 40042 en el health del gateway. 10202 y las bajas 90004 y 10063 se mantienen |

**[NOTE]**
[Resultados por página](browser-check.json). El control negativo está en [baseline-check.json](baseline-check.json). Ambos se generaron con `scripts/security/csp-browser-check.mjs`.

## 2. ASVS

**[SPEC]**
[Actualización propuesta](asvs-update.csv) de la fila 3.4.3 de la [matriz del 22/12](../2026-12-22/asvs-matrix.csv). La matriz anterior se conserva sin cambios.

**[?]**
Falta recorrer las páginas privadas con sesión real y ejecutar el DAST sobre la revisión que se integre. Ese DAST tiene que confirmar que desaparecen 10063 y los 90004 de COOP y CORP con las cabeceras nuevas de Caddy (debería quedar solo COEP). Hasta entonces 3.4.3 queda como parcial local.

## 3. Historial

**[NOTE]**
- 1.0.0 · Ensayo local de la política con nonce.
