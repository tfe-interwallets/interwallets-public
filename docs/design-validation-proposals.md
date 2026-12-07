# Propuestas de diseño para validar con el equipo

**Versión 1.0.0** · InterWallets · 2026-12-07

## Cómo usar este registro

**[NOTE]** Cada fila recoge una decisión abierta. Al revisarla, completá «Decisión del equipo» con el acuerdo o ajuste concreto y actualizá «Estado». Las referencias para la revisión son el capítulo 4 del TFM (documento interno del equipo) y las [pantallas de Pencil](../design/interwallets.pen).

Junco, Sauce y Ceibo son ejemplos de la demo. Las reglas de la interfaz deben funcionar con cualquier proveedor según sus cuentas, permisos, monedas y capacidades. El escenario de prueba incluye una cuarta billetera con dos cuentas y un nombre largo en Billeteras, Saldos, Movimientos y Transferencias. El panel de Notificaciones se conserva en Pencil como propuesta futura.

## Acceso y sesión

**[?]**

| Tema | Propuesta a validar | Estado | Decisión del equipo |
| --- | --- | --- | --- |
| Proveedor de identidad | Probar Clerk para la entrega rápida. Antes de elegirlo, confirmar si la defensa requiere funcionamiento sin conexión y si la demo usará una instancia de desarrollo o de producción. | Pendiente de validación | |
| Verificación reforzada | Usar un código temporal de una app autenticadora (TOTP) con una cuenta de prueba preparada. Pedir verificación reciente para vincular una billetera o confirmar un envío. Acordar durante cuánto tiempo se considera reciente. | Pendiente de validación | |
| Continuación tras verificar | Mostrar la acción que se autoriza. Si el código es válido, continuar una sola vez con esa misma vinculación u orden. Si la persona cancela, volver al resumen. | Pendiente de validación | |
| Inactividad | Cerrar la sesión tras 10 minutos de inactividad. Al minuto 9, ofrecer «Seguir en la sesión» y «Cerrar sesión». Al expirar, explicar el motivo en Acceso. | Pendiente de validación | |
| Regreso tras iniciar sesión | Si vuelve la misma persona, recuperar la vista anterior o el borrador para revisarlo. Si ya confirmó el envío, abrir la operación en Historial. | Pendiente de validación | |
| Intentos de ingreso | Al superar el límite de intentos, conservar el correo, mostrar cuánto falta y habilitar «Ingresar» al terminar la espera. Se proponen 5 minutos. | Pendiente de validación | |

## Billeteras y permisos

**[?]**

| Tema | Propuesta a validar | Estado | Decisión del equipo |
| --- | --- | --- | --- |
| Permiso vencido | Conservar visible el proveedor con «Permiso vencido» y una acción «Renovar» para sus cuentas. Hasta renovar, ocultar sus saldos y movimientos y bloquear nuevos envíos. Mantener consultable el historial propio ya registrado en InterWallets. | Pendiente de validación | |
| Permisos y capacidades de la cuenta | Mantener visible una cuenta inhabilitada en el selector y explicar el motivo. Distinguir permiso de solo consulta, envíos no admitidos y fallo temporal. Ofrecer reintento ante un fallo temporal y evaluar por separado si la cuenta admite recibir. | Pendiente de validación | |
| Rol global de solo consulta | Usarlo como escenario de prueba. Permitir consultar el historial propio y explicar por qué «Nueva transferencia» está deshabilitada. | Pendiente de validación | |

## Saldos

**[?]**

| Tema | Propuesta a validar | Estado | Decisión del equipo |
| --- | --- | --- | --- |
| Dato desactualizado con permiso vigente | Mostrar el último importe conocido con su fecha y hora, y excluirlo de la suma actualizada. Si todos son antiguos, mostrar «Sin saldos actualizados». Acordar el umbral de antigüedad. | Pendiente de validación | |
| Resumen disponible | Sumar únicamente saldos disponibles, vigentes y de la misma moneda. Si la cobertura es parcial, indicarlo e identificar qué cuentas o proveedores entran en la suma. Mostrar el saldo contable en su cuenta cuando el proveedor lo informe. | Pendiente de validación | |
| Datos de prueba | Configurar Junco con saldo disponible, Sauce con disponible y contable, y Ceibo con contable únicamente. El resumen debe responder al tipo de saldo recibido aunque cambie el contrato de un proveedor. | Pendiente de validación | |

## Transferencias

**[?]**

| Tema | Propuesta a validar | Estado | Decisión del equipo |
| --- | --- | --- | --- |
| Cuentas del mismo proveedor | Permitir envíos entre cuentas propias distintas de un mismo proveedor cuando sean compatibles. Usar Junco → Sauce para demostrar el recorrido entre proveedores. | Pendiente de validación | |
| Cambio de saldo al confirmar | Volver a comprobar el saldo disponible. Si alcanza, continuar con la orden confirmada. Si es insuficiente, conservar los campos e indicar cuánto hay disponible para que la persona ajuste el importe o el origen. | Pendiente de validación | |
| Permiso vencido al confirmar | Ofrecer «Renovar», recuperar el borrador y actualizar el saldo. Solicitar una nueva confirmación antes de enviar. | Pendiente de validación | |
| Orden rechazada antes del débito | Si la validación impidió crear la orden, explicar el problema en el formulario. Si la orden fue registrada y rechazada, mostrar en Historial el motivo y «No se debitó dinero». | Pendiente de validación | |
| Corte de conexión al confirmar | Comprobar si se registró la misma orden antes de permitir otro envío. Si sigue sin respuesta, ofrecer «Volver a consultar». | Pendiente de validación | |
| Débito confirmado y resultado incierto | Mantener el envío pendiente hasta confirmar la acreditación o la devolución. Si se devuelve el importe, indicar la cuenta que lo recibió. | Pendiente de validación | |
| Seguimiento de un envío pendiente | Consultar el estado al abrir el detalle y ofrecer «Consultar estado». Actualizar juntos la fila y el detalle. Si falla la consulta, conservar el último estado con su hora y permitir reintentar. | Pendiente de validación | |

## Movimientos

**[?]**

| Tema | Propuesta a validar | Estado | Decisión del equipo |
| --- | --- | --- | --- |
| Búsqueda | Buscar por concepto parcial o identificador en todo el conjunto que cumpla los filtros, incluidas las páginas siguientes. Usar «Pago de internet» como caso de la demo. | Pendiente de validación | |
| Combinación de filtros | Filtrar por fecha, billetera, cuenta y estado. Aceptar cualquiera de las opciones elegidas dentro de un filtro y exigir coincidencia entre filtros distintos. Marcar una billetera selecciona todas sus cuentas. | Pendiente de validación | |
| Aplicar y limpiar | «Listo» prepara el rango de fechas. «Limpiar» quita los filtros del panel y conserva el texto buscado. «Aplicar» actualiza la lista y vuelve a la primera página. Cerrar el panel descarta los cambios sin aplicar. | Pendiente de validación | |
| Orden y navegación | Ordenar por fecha y hora de operación, de más reciente a más antigua, antes de paginar. Desempatar por proveedor, cuenta e identificador. Mantener la posición si solo cambia el estado y recuperar la página y los filtros al cerrar un detalle. | Pendiente de validación | |
| Búsqueda sin coincidencias | Si respondieron todas las cuentas seleccionadas, mostrar «Sin coincidencias». Si solo respondieron algunas, indicar «Sin coincidencias en los datos disponibles». El aviso identifica a los proveedores que fallaron y permite reintentar conservando la búsqueda y los filtros. Si ninguno de los seleccionados respondió, mostrar error de consulta. | Pendiente de validación | |
