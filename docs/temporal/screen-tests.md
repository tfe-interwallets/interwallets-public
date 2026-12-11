# Pantallas y estados web
**Version 1.3.0** · InterWallets · 2026-12-10

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` para ubicar las pantallas y sus estados.

**[NOTE]**
Desde la Integración 1 las pantallas privadas consumen `/api/bff/*` → api-gateway → servicios, que responden datos mockeados **en memoria y no persistentes**, solo camino feliz (ver `docs/implementation/integration-1-Full-Back-mocks.md`). Las filas marcadas **[ESCENARIO-DESACTIVADO]** dependían de parámetros del mock MSW del front (`?scenario=`, `?fail=`, `?demo=`, `?result=`, `?verification=`, `?accounts=all`) que hoy se ignoran. Se conservan para la iteración de pruebas de escenarios. Los IDs con fecha (`IW-261201-…`) ahora usan la fecha del día (`IW-<aammdd de hoy>-…`).

---

## 1. Acceso

**[SPEC]**

Pantalla [Acceso](http://localhost:3000/login). La raíz `/` redirige a esta pantalla. Las rutas privadas requieren una cuenta de prueba.

| Estado | URL o cómo llegar |
| --- | --- |
| Carga de ingreso | **Ingresar** con una cuenta válida. |
| Campos inválidos | **Ingresar** con campos vacíos o con un correo inválido. |
| Contraseña visible u oculta | Icono del ojo en el campo de contraseña. |
| Credenciales incorrectas o servicio no disponible | Usá el caso correspondiente de [Cuentas de prueba de Acceso](access-test-accounts.md). |
| Sin sesión | Abrí cualquier ruta privada desde una sesión nueva del navegador. |
| Carrusel | Abrí Acceso en una ventana de al menos 768 px. |

## 2. Saldos

**[SPEC]**

Pantalla [Saldos](http://localhost:3000/balances).

| Estado | URL o cómo llegar |
| --- | --- |
| Carga inicial y consulta completa | Abrí o recargá Saldos. |
| Actualización | **Actualizar**, después de la primera consulta. |
| **[ESCENARIO-DESACTIVADO]** Consulta parcial (Ceibo sin responder) y recuperación | Antes: la primera consulta del mock venía sin Ceibo y **Actualizar** la completaba (`query=initial\|refresh`). |
| Error de consulta | Sin URL propia. Se muestra si falla la solicitud a `/api/bff/balances` (por ejemplo, con query-service apagado). |

## 3. Movimientos

**[SPEC]**

Pantalla [Movimientos](http://localhost:3000/movements).

| Estado | URL o cómo llegar |
| --- | --- |
| Carga inicial e historial completo | Abrí o recargá Movimientos. |
| **[ESCENARIO-DESACTIVADO]** Sin movimientos | [Historial vacío](http://localhost:3000/movements?scenario=empty) |
| **[ESCENARIO-DESACTIVADO]** Consulta parcial | [Historial parcial](http://localhost:3000/movements?scenario=partial) |
| **[ESCENARIO-DESACTIVADO]** Error de consulta | [Error del historial](http://localhost:3000/movements?scenario=error) |
| Reintento en curso | **Reintentar** desde el error (la consulta parcial depende de un escenario desactivado). |
| Buscador abierto y búsqueda con coincidencias | Abrí la lupa. Buscá `internet` o `0043`. |
| Sin resultados | Buscá `farmacia`. En consulta parcial aparece «Sin coincidencias en los datos disponibles». |
| Filtros abiertos o aplicados | **Filtros** → elegí fecha, billetera, cuenta o estado → **Aplicar**. |
| Selección parcial de una billetera | **Filtros** → desplegá Junco → seleccioná solo **Ahorros**. |
| Calendario sin fecha, con inicio o con rango completo | **Filtros** → **Personalizado**. Elegí una fecha de hace 6 días y la de hoy, en ese orden. |
| Historial de una billetera o cuenta | [Junco](http://localhost:3000/movements?provider=junco) · [Ahorros de Junco](http://localhost:3000/movements?provider=junco&account=9076) |
| Página siguiente o selector de cantidad | **Siguiente** o **Movimientos por página**, al pie del historial. |
| Detalle completado, pendiente o rechazado | Abrí «Pago de internet», «Envío a Junco» o «Envío a Sauce», respectivamente. «Envío a Sauce» está en la página 2 con el tamaño predeterminado. |

## 4. Billeteras

**[SPEC]**

Pantalla [Billeteras](http://localhost:3000/wallets). Los vínculos se guardan en memoria de consent-service por usuario: se conservan al recargar y entre pestañas, y vuelven al estado inicial al reiniciar el servicio. Junco muestra siempre sus dos cuentas.

| Estado | URL o cómo llegar |
| --- | --- |
| Carga inicial y billeteras vinculadas | Abrí o recargá Billeteras. |
| **[ESCENARIO-DESACTIVADO]** Junco con dos cuentas | [Todas las cuentas](http://localhost:3000/wallets?accounts=all) |
| **[ESCENARIO-DESACTIVADO]** Sin billeteras vinculadas | [Billeteras vacías](http://localhost:3000/wallets?scenario=empty) |
| **[ESCENARIO-DESACTIVADO]** Consulta parcial | [Billeteras con consulta parcial](http://localhost:3000/wallets?scenario=partial) |
| **[ESCENARIO-DESACTIVADO]** Error de consulta | [Billeteras con error](http://localhost:3000/wallets?scenario=error) |
| Reintento en curso | **Reintentar** en la tarjeta de Junco o en el aviso de error general. |
| Proveedores ya vinculados | **Vincular** desde la pantalla inicial con las tres billeteras vinculadas. |
| **[ESCENARIO-DESACTIVADO]** Elegir proveedor, consentimiento y vinculación | [Billeteras vacías](http://localhost:3000/wallets?scenario=empty) → **Vincular** → **Junco** → **Autorizar**. |
| Confirmación de revocación y tarjeta revocada | **Opciones de Junco** → **Revocar acceso** → **Revocar**. |
| Consentimiento de reactivación y acceso recuperado | En una tarjeta revocada, **Reactivar acceso** → **Autorizar**. |
| **[ESCENARIO-DESACTIVADO]** Error al vincular | [Vinculación con error](http://localhost:3000/wallets?scenario=empty&fail=link) → **Vincular** → **Junco** → **Autorizar**. |
| **[ESCENARIO-DESACTIVADO]** Error al revocar | [Revocación con error](http://localhost:3000/wallets?fail=revoke) → **Opciones de Junco** → **Revocar acceso** → **Revocar**. Junco debe estar vinculado. |
| **[ESCENARIO-DESACTIVADO]** Error al reactivar | Revocá Junco en Billeteras. En la misma pestaña abrí [Reactivación con error](http://localhost:3000/wallets?fail=reactivate) → **Reactivar acceso** → **Autorizar**. |

## 5. Transferencias

**[SPEC]**

Pantalla [Transferencias](http://localhost:3000/transfers). Los envíos se guardan en memoria de transfer-service por usuario: se conservan al recargar y vuelven a los datos iniciales al reiniciar el servicio. Un envío queda **rechazado** si supera el saldo de origen; si no, **completado**. **Consultar estado** resuelve la pendiente sembrada como completada.

| Estado | URL o cómo llegar |
| --- | --- |
| Formulario y selectores de cuentas | **Nueva transferencia** → **Cuenta de origen** → **Cuenta de destino**. |
| **[ESCENARIO-DESACTIVADO]** Sin destino compatible | [Una sola cuenta](http://localhost:3000/transfers?scenario=single) → elegí **Sauce** como origen. |
| Validaciones del importe | Elegí las dos cuentas y usá **Revisar transferencia** con el importe vacío, `0`, `abc`, `12,345` o un importe superior al saldo. |
| Confirmación, envío en curso y completado | Desde el formulario, elegí dos cuentas e ingresá un importe válido → **Revisar transferencia** → **Confirmar**. |
| **[ESCENARIO-DESACTIVADO]** Envío rechazado | [Rechazo simulado](http://localhost:3000/transfers?result=rejected) → enviá una transferencia. |
| **[ESCENARIO-DESACTIVADO]** Envío pendiente de verificación | [Envío pendiente](http://localhost:3000/transfers?result=pending) → enviá una transferencia. |
| Historial con envíos y sin envíos | [Historial](http://localhost:3000/transfers?tab=history) · **[ESCENARIO-DESACTIVADO]** [Historial vacío](http://localhost:3000/transfers?tab=history&scenario=empty) |
| Búsqueda con o sin resultados | En el historial, abrí la lupa y buscá `Junco`, `0042` o `IW-0000`. |
| Filtros y rango de fechas | En el historial, abrí **Filtros** y elegí una fecha o un estado → **Aplicar**. |
| Paginación y cantidad por página | En el historial, usá **Siguiente** o **Transferencias por página**. |
| Detalle y consulta de estado | Desde el historial, abrí un envío. Si figura **Pendiente**, usá **Consultar estado** en el detalle. |
| **[ESCENARIO-DESACTIVADO]** Consulta que sigue pendiente o que resuelve en rechazo | Abrí [Sigue pendiente](http://localhost:3000/transfers?tab=history&verification=pending) o [Verificación rechazada](http://localhost:3000/transfers?tab=history&verification=rejected) → **Envío a Junco** pendiente → **Consultar estado**. |

## 6. Mi perfil, sesión y notificaciones

**[SPEC]**

| Pantalla o estado | URL o cómo llegar |
| --- | --- |
| Mi perfil | [Mi perfil](http://localhost:3000/profile) o avatar **LT** → **Mi perfil**. |
| Primera apertura automática de la Guía rápida | [Iniciá sesión](http://localhost:3000/login) en un perfil de navegador que aún no haya abierto la guía. |
| Guía rápida | Avatar **LT** o **Lucía Torres** → **Guía rápida**, o **Alt + Shift + G** desde cualquier pantalla privada (**Opción + Shift + G** en Mac). |
| Sesión cerrada | Avatar **LT** → **Cerrar sesión**. |
| Notificaciones con una sin leer | Campana del encabezado en una sesión nueva. En móvil abre un panel inferior. |
| Notificaciones leídas | Campana → **Marcar como leída**, o abrí «Transferencia completada» desde el panel. |

## 7. Historial de cambios

**[NOTE]**

- 1.3.0 · Integración 1: datos desde el backend mockeado; escenarios del mock MSW marcados como desactivados.
- 1.2.0 · Accesos al formulario, historial y estados de Transferencias.
- 1.1.0 · Guía acotada a URLs y accesos a estados.
