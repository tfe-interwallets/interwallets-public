# Pantallas y estados web
**Version 1.2.0** · InterWallets · 2026-12-08

---

## AI READING INSTRUCTION

Leé los bloques `[SPEC]` para ubicar las pantallas y sus estados.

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
| Carga inicial y consulta parcial | Abrí o recargá Saldos. |
| Actualización y consulta completa | **Actualizar**, después de la primera consulta. |
| Error de consulta | Sin URL propia. Se muestra si falla la solicitud a `/api/demo/balances`. |

## 3. Movimientos

**[SPEC]**

Pantalla [Movimientos](http://localhost:3000/movements).

| Estado | URL o cómo llegar |
| --- | --- |
| Carga inicial e historial completo | Abrí o recargá Movimientos. |
| Sin movimientos | [Historial vacío](http://localhost:3000/movements?scenario=empty) |
| Consulta parcial | [Historial parcial](http://localhost:3000/movements?scenario=partial) |
| Error de consulta | [Error del historial](http://localhost:3000/movements?scenario=error) |
| Reintento en curso | **Reintentar** desde la consulta parcial o el error. |
| Buscador abierto y búsqueda con coincidencias | Abrí la lupa. Buscá `internet` o `IW-261201-0043`. |
| Sin resultados | Buscá `farmacia`. En consulta parcial aparece «Sin coincidencias en los datos disponibles». |
| Filtros abiertos o aplicados | **Filtros** → elegí fecha, billetera, cuenta o estado → **Aplicar**. |
| Selección parcial de una billetera | **Filtros** → desplegá Junco → seleccioná solo **Ahorros**. |
| Calendario sin fecha, con inicio o con rango completo | **Filtros** → **Personalizado**. Elegí el 25 de noviembre y el 1 de diciembre de 2026, en ese orden. |
| Historial de una billetera o cuenta | [Junco](http://localhost:3000/movements?provider=junco) · [Ahorros de Junco](http://localhost:3000/movements?provider=junco&account=9076) |
| Página siguiente o selector de cantidad | **Siguiente** o **Movimientos por página**, al pie del historial. |
| Detalle completado, pendiente o rechazado | Abrí «Pago de internet», «Envío a Junco» o «Envío a Sauce», respectivamente. «Envío a Sauce» está en la página 2 con el tamaño predeterminado. |

## 4. Billeteras

**[SPEC]**

Pantalla [Billeteras](http://localhost:3000/wallets). Los vínculos se conservan al recargar la pestaña. Usá una sesión nueva del navegador para recuperar el estado inicial simulado.

| Estado | URL o cómo llegar |
| --- | --- |
| Carga inicial y billeteras vinculadas | Abrí o recargá Billeteras. |
| Junco con dos cuentas | [Todas las cuentas](http://localhost:3000/wallets?accounts=all) |
| Sin billeteras vinculadas | [Billeteras vacías](http://localhost:3000/wallets?scenario=empty) |
| Consulta parcial | [Billeteras con consulta parcial](http://localhost:3000/wallets?scenario=partial) |
| Error de consulta | [Billeteras con error](http://localhost:3000/wallets?scenario=error) |
| Reintento en curso | **Reintentar** en la tarjeta de Junco o en el aviso de error general. |
| Proveedores ya vinculados | **Vincular** desde la pantalla inicial con las tres billeteras vinculadas. |
| Elegir proveedor, consentimiento y vinculación | [Billeteras vacías](http://localhost:3000/wallets?scenario=empty) → **Vincular** → **Junco** → **Autorizar**. |
| Confirmación de revocación y tarjeta revocada | **Opciones de Junco** → **Revocar acceso** → **Revocar**. |
| Consentimiento de reactivación y acceso recuperado | En una tarjeta revocada, **Reactivar acceso** → **Autorizar**. |
| Error al vincular | [Vinculación con error](http://localhost:3000/wallets?scenario=empty&fail=link) → **Vincular** → **Junco** → **Autorizar**. |
| Error al revocar | [Revocación con error](http://localhost:3000/wallets?fail=revoke) → **Opciones de Junco** → **Revocar acceso** → **Revocar**. Junco debe estar vinculado. |
| Error al reactivar | Revocá Junco en Billeteras. En la misma pestaña abrí [Reactivación con error](http://localhost:3000/wallets?fail=reactivate) → **Reactivar acceso** → **Autorizar**. |

## 5. Transferencias

**[SPEC]**

Pantalla [Transferencias](http://localhost:3000/transfers). Los envíos simulados se conservan al recargar la pestaña. Usá una pestaña nueva para recuperar los datos iniciales.

| Estado | URL o cómo llegar |
| --- | --- |
| Formulario y selectores de cuentas | **Nueva transferencia** → **Cuenta de origen** → **Cuenta de destino**. |
| Sin destino compatible | [Una sola cuenta](http://localhost:3000/transfers?scenario=single) → elegí **Sauce** como origen. |
| Validaciones del importe | Elegí las dos cuentas y usá **Revisar transferencia** con el importe vacío, `0`, `abc`, `12,345` o un importe superior al saldo. |
| Confirmación, envío en curso y completado | Desde el formulario, elegí dos cuentas e ingresá un importe válido → **Revisar transferencia** → **Confirmar**. |
| Envío rechazado | [Rechazo simulado](http://localhost:3000/transfers?result=rejected) → enviá una transferencia. |
| Envío pendiente de verificación | [Envío pendiente](http://localhost:3000/transfers?result=pending) → enviá una transferencia. |
| Historial con envíos y sin envíos | [Historial](http://localhost:3000/transfers?tab=history) · [Historial vacío](http://localhost:3000/transfers?tab=history&scenario=empty) |
| Búsqueda con o sin resultados | En el historial, abrí la lupa y buscá `Junco`, `IW-261201-0042` o `IW-0000`. |
| Filtros y rango de fechas | En el historial, abrí **Filtros** y elegí una fecha o un estado → **Aplicar**. |
| Paginación y cantidad por página | En el historial, usá **Siguiente** o **Transferencias por página**. |
| Detalle y consulta de estado | Desde el historial, abrí un envío. Si figura **Pendiente**, usá **Consultar estado** en el detalle. |
| Consulta que sigue pendiente o que resuelve en rechazo | Abrí [Sigue pendiente](http://localhost:3000/transfers?tab=history&verification=pending) o [Verificación rechazada](http://localhost:3000/transfers?tab=history&verification=rejected) → **Envío a Junco** pendiente → **Consultar estado**. |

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

- 1.2.0 · Accesos al formulario, historial y estados de Transferencias.
- 1.1.0 · Guía acotada a URLs y accesos a estados.
