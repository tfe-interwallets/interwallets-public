# OE4 · Protección CSRF por formulario y acción
**Version 1.0.0** · InterWallets · 22/12/2026 (Argentina)

---

## AI READING INSTRUCTION

Leé `[SPEC]` para el control de cada superficie, `[NOTE]` para el origen del análisis y `[?]` para la decisión pendiente.

---

## 1. Superficies que cambian estado

**[SPEC]**
La web no usa formularios HTML que envíen datos a una ruta propia. Las acciones con efecto pasan por Server Actions, por Auth.js o por el BFF. Base: main 7a82a89 y la rama `test/e3-verification`.

| Superficie | Acciones | Control | Prueba |
|---|---|---|---|
| Server Actions (`lib/access/sign-in.ts`, `sign-out.ts`) | Iniciar acceso, verificación reforzada, cerrar sesión | Next.js acepta solo POST y aborta la acción si `Origin` no coincide con `X-Forwarded-Host` o `Host`. La cookie de sesión de Auth.js es `HttpOnly` y `SameSite=Lax`. | [Build real](csrf-tests.csv): 200 con el mismo origen y rechazo con origen ajeno, también detrás del proxy |
| Auth.js (`/api/auth/*`) | Inicio y cierre de sesión propios | Token CSRF de doble envío en cookie y formulario | Comportamiento de la librería, sin prueba propia |
| BFF (`/api/bff/*`) | Crear y confirmar transferencias, vincular, renovar y revocar billeteras | **Nuevo:** `lib/server/same-origin.ts` responde 403 a POST y DELETE con `Sec-Fetch-Site` distinto de `same-origin` o con `Origin` de otro host, antes de leer la sesión. Además: `SameSite=Lax`, lista cerrada de rutas y scopes en el backend. | `same-origin.test.ts` (15 casos) y `route.test.ts` (4 casos de integración) |

**[NOTE]**
Next.js solo comprueba el origen de las Server Actions. Los Route Handlers como el BFF no tenían control de origen: su protección dependía solo de `SameSite=Lax`. Esa cookie no viaja en un POST entre sitios, pero sí entre subdominios del mismo sitio. Con `app.` y `auth.` bajo un mismo dominio, un XSS en otro subdominio podía enviar POST con cookie. La comprobación de origen cierra ese caso. Las peticiones sin `Origin` ni `Sec-Fetch-Site` no vienen de un navegador y no llevan cookie ambiental.

## 2. Alerta ZAP 10202

**[SPEC]**
ZAP 10202 (*Absence of Anti-CSRF Tokens*) busca un campo de token en los formularios HTML. En la línea base 49960424525 señala el formulario de acceso en tres instancias. Ese formulario es una Server Action sin token, protegida por la comprobación de origen. La prueba del build real muestra el rechazo con un origen ajeno.

**[?]**
Propuesta para el equipo: marcar 10202 como `IGNORE` en `.zap/rules.tsv`, con el motivo y el enlace a este documento, solo para las instancias del formulario de acceso. Hasta que se decida, queda en `WARN`. #58 ya proponía `IGNORE` con este argumento, pero sin las pruebas.

## 3. Historial

**[NOTE]**
- 1.0.0 · Revisión por superficie. Recupera el análisis de la sección 9 de `docs/security-dast.md` en #58 (rama `fix/zap-remediation`) y añade la comprobación de origen del BFF.
