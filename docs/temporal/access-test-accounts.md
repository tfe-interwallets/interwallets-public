# Cuentas de prueba de Acceso

**[SPEC]** Estas cuentas son sintéticas y funcionan mientras la web use el mock de MSW. Con la web en ejecución, abrí [Acceso local](http://localhost:3000/login), completá ambos campos y pulsá **Ingresar**. Si cambiaste `WEB_PORT`, usá el puerto configurado.

| Caso | Correo | Contraseña | Resultado esperado |
| --- | --- | --- | --- |
| Ingreso directo | `ana@ejemplo.com` | `DemoMaiz26` | El primer intento devuelve 200 y abre `/balances` con el título «Saldos». |
| Contraseña incorrecta | `ana@ejemplo.com` | `DemoMaiz25` | Aparece «Credenciales incorrectas» (401). Corregí la contraseña a `DemoMaiz26` para ingresar. |
| Caída temporal | `demora@example.test` | `DemoMaiz26` | El primer intento muestra «Servicio no disponible» (503). Pulsá **Reintentar** con los mismos datos y se abrirá `/balances` (200). |

**[NOTE]** Para repetir la caída, recargá `/login` antes de empezar. Mantené la página abierta entre el error y el reintento. Para probar el acceso privado desde cero, usá una sesión nueva del navegador o eliminá la cookie de demo `iw-demo-session`.

Al integrar la API real, retirá esta tabla y actualizá sus enlaces. Los escenarios actuales están definidos en el [handler de Acceso](../../apps/web/mocks/handlers/access.ts).
