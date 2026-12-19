# Evaluación de extensibilidad (OE7, sección 4.3.4)
**Versión 1.1.0** · InterWallets · 2026-12-17

## 1. Pregunta y referencia

**[SPEC]** ¿Qué cambia al incorporar un tercer proveedor de lectura y qué funciones de los dos anteriores se conservan? Se aplican el método de 3.3.6, CU-09, RF-36, RF-37, RNF-25, RNF-26 y RNF-29.

- Base reproducible con dos proveedores de lectura activos, ancestro común del PR 55 y su destino al revisarlo, `1c3afd7716878b99b853dc5a8191507caf21f94d`.
- Primera extensión de Martín, `4c1425261b4a121c46487c7b63c127f7fe0b731a`. Sin documentación, 9 archivos, +366 y −32. No habilitaba las cuentas de C en modo integrado.
- Segunda medición, extensión corregida de esta rama. Comparar siempre con la misma base. La etiqueta histórica `oe7-referencia` no se pudo resolver y no se presupone que coincida con la base elegida.

**[NOTE]** La base ya incluía el simulador C, su semilla y controles de fallo, el esqueleto del adaptador, las URL, las políticas de resiliencia y las filas iniciales de capacidades. Se mide el esfuerzo incremental de integración. El diseño y desarrollo del simulador ya estaban realizados.

## 2. Cambios acumulados respecto de la base

**[SPEC]** Se excluyen los documentos y se separan los medios de validación para evitar atribuirlos al código de producción.

| Grupo | Archivos | Altas | Bajas |
| --- | ---: | ---: | ---: |
| Adaptador C y registro HTTP resiliente | 2 | 183 | 20 |
| Migración V3 de capacidades | 1 | 3 | 0 |
| Consentimientos, catálogo, modelo de proveedor, respuesta y alcance | 5 | 27 | 14 |
| Web, color, tipo de respuesta y controles de permiso | 4 | 14 | 8 |
| Pruebas Java y web | 6 | 255 | 8 |
| Ensayo HTTP reproducible | 1 | 302 | 0 |
| **Total** | **19** | **784** | **50** |

Para repetir el conteo con el cambio guardado en Git, ejecutar desde la raíz.

```sh
git diff --numstat 1c3afd7716878b99b853dc5a8191507caf21f94d 4c1425261b4a121c46487c7b63c127f7fe0b731a -- . ':(exclude)docs/**'
git diff --numstat 1c3afd7716878b99b853dc5a8191507caf21f94d HEAD -- . ':(exclude)docs/**'
```

**[NOTE]** El puerto, el modelo común de consulta, los adaptadores A y B y la lógica de consultas se conservaron. Los campos en español, los centavos en texto, la paginación y las fechas locales quedan dentro del adaptador. Se reutilizaron las validaciones de `ProviderReads`. Ver el [mapeo de contratos](../implementation/provider-contract-mapping.md).

**[SPEC]** La corrección sí requirió una regla general de consentimientos y una ampliación de la respuesta pública. El catálogo distingue titularidad de capacidad de transferencia. El servicio rechaza un permiso de transferencia no admitido y excluye esas cuentas del listado transferible incluso ante permisos históricos. La web usa `supportsTransfers` para mostrar las opciones correspondientes. A y B conservan esa capacidad. La medición acredita reutilización del modelo y del puerto, pero no demuestra que toda extensión sea solo configuración ni el cumplimiento literal de la ausencia de cambios en reglas comunes de RF-36.

## 3. Procedimiento y resultados

**[SPEC]** Entorno local con JDK 25, Node 24, pnpm 10.33.3, Docker y PostgreSQL 17. En Windows usar `.\gradlew.bat` en lugar de `./gradlew`. Con dependencias instaladas mediante `pnpm install --frozen-lockfile`, ejecutar desde la raíz.

```sh
./gradlew :backend:integration-service:test :backend:consent-service:test :backend:query-service:test :backend:simulators:sim-c:test :backend:transfer-service:test
pnpm test:web --maxWorkers=1
pnpm --filter web run typecheck
./gradlew :backend:simulators:sim-a:bootJar :backend:simulators:sim-b:bootJar :backend:simulators:sim-c:bootJar :backend:integration-service:bootJar :backend:consent-service:bootJar :backend:query-service:bootJar
node scripts/oe7-smoke.mjs
```

- 275 pruebas Java aprobadas sin omisiones. Integración 48, consentimientos 49, consultas 52, simulador C 1 y transferencias 125. Incluye las pruebas previas de los adaptadores A (10) y B (5).
- 135 pruebas web aprobadas y comprobación de tipos correcta.
- El [ensayo HTTP](../../scripts/oe7-smoke.mjs) inicia servicios en puertos aleatorios de la interfaz local, con bases temporales, claves efímeras y un emisor OIDC de prueba. Activa el modo integrado y usa descubrimiento estático. No requiere credenciales del despliegue.
- Se vincularon las dos cuentas de C al titular principal y ninguna al secundario. La solicitud de alcance TRANSFER para C devolvió HTTP 400. Se verificaron 152000 y 8750000 centavos, tres movimientos y un único movimiento entre el 15 de enero de 2026 a las 12:00 UTC y el día 20 a las 03:00 UTC inclusive.
- Con A, B y C vinculados, solo A y B aportaron cuentas transferibles. Al desactivar C, A y B conservaron el estado `ok` y C pasó a `unavailable`. Tras reactivarlo se recuperaron los importes.

## 4. Límites de la evidencia

**[NOTE]** El ensayo conecta consentimientos, consultas, integración y simuladores. No atraviesa el navegador, el gateway ni Keycloak real y no ejecuta una orden de transferencia. Las regresiones de transferencias y de interfaz se probaron por separado. El entorno de pruebas difiere del despliegue y no mide rendimiento.

**[NOTE]** Las cuentas proceden de la copia del catálogo de consentimientos. El método `accounts()` del adaptador se prueba por separado. La duplicación exige sincronizar semillas y titularidad. C no admite transferencias en InterWallets. HMAC está declarado sin firma efectiva (D-09). La fecha se normaliza al inicio del día en Buenos Aires y el filtro inclusivo se aplica al instante normalizado. No se recupera la hora original.

## 5. Historial

**[NOTE]** 1.1.0 · Se distinguen la integración inicial y la corrección para el modo integrado. Se incorpora el ensayo HTTP y se fija la base mediante SHA.
