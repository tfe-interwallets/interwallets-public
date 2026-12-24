# Content Security Policy de la web
**Version 1.1.0** · InterWallets · 23/12/2026

---

## AI READING INSTRUCTION

Leé `[SPEC]` para operar y modificar la política. `[NOTE]` explica las decisiones y `[?]` delimita la evidencia.

---

## 1. Qué resuelve

**[SPEC]**
| Campo | Valor |
| --- | --- |
| Alerta | ZAP 10038, *Content Security Policy Header Not Set*, en la línea base 49960424525 sobre 1c3afd7 |
| Requisitos | ASVS 5.0.0 3.4.3 · amenaza T-17 · RNF-45 |
| Código | `apps/web/proxy.ts`, `apps/web/lib/server/content-security-policy.ts`, `apps/web/app/layout.tsx`, `apps/web/app/not-found.tsx` |
| Pruebas | `proxy.test.ts`, `content-security-policy.test.ts` y `scripts/security/csp-browser-check.mjs` |
| Evidencia | [Ensayo del 22/12](../results/oe4/2026-12-22-web-csp/README.md) |

## 2. Política

**[SPEC]**
`proxy.ts` genera en cada petición un nonce de 128 bits y envía la política en la petición, para que Next.js aplique el nonce a sus scripts y estilos, y en la respuesta.

| Directiva | Producción | Motivo |
| --- | --- | --- |
| `script-src` | `'self' 'nonce-…' 'strict-dynamic'` | Solo ejecutan los scripts con el nonce. `'strict-dynamic'` habilita los fragmentos que esos scripts cargan. Sin `'unsafe-inline'` ni `'unsafe-eval'`. |
| `style-src` | `'self' 'nonce-…'` | Hojas de estilo propias y estilos inline de Next.js con nonce. |
| `style-src-attr` | `'unsafe-inline'` | React y `next/image` generan atributos `style="…"`, que no admiten nonce. |
| `img-src` | `'self' blob: data:` | Imágenes de `public/` y del optimizador. |
| `connect-src` | `'self'` | El navegador solo llama al BFF y a Auth.js. El gateway y Keycloak se consultan desde el servidor. |
| `form-action` | `'self'` + origen de `AUTH_KEYCLOAK_ISSUER` | La Server Action de acceso redirige a Keycloak. |
| `frame-ancestors` | `'none'` | Refuerza `X-Frame-Options: DENY` de Caddy. |
| `object-src`, `base-uri` | `'none'`, `'self'` | Sin plugins ni cambio de la URL base. |
| `upgrade-insecure-requests` | Sí | Solo en producción. |

**[SPEC]**
- Todas las páginas se renderizan por petición: el layout raíz llama a `connection()`. Una página prerenderizada tendría scripts sin nonce y el navegador los bloquearía. No reintroducir páginas estáticas ni Partial Prerendering sin revisar la política.
- Las páginas propias de Auth.js (`/api/auth/error`, `/api/auth/signout`) reciben una política fija sin scripts: `default-src 'none'`, estilos inline y `form-action` hacia la web y Keycloak.
- El BFF (`/api/bff/*`) responde JSON y no recibe la cabecera. Tampoco los archivos de `_next/static` y `_next/image`.
- `app/not-found.tsx` reemplaza la página 404 de Next.js, que incluye un `<style>` sin nonce.
- En desarrollo se añaden `'unsafe-eval'` y estilos inline, que necesitan React y la capa de errores de Next.js, y se omite `upgrade-insecure-requests`.

**[NOTE]**
El nonce exige renderizado dinámico, sin caché de página en CDN. En el prototipo las páginas privadas ya eran dinámicas por la sesión. El cambio afecta solo a `/login` y a la 404. Caddy sigue enviando HSTS, `nosniff`, `Referrer-Policy` y `X-Frame-Options`, y en el sitio de la app también `Permissions-Policy` (sin cámara, micrófono, ubicación, pagos, USB ni Topics), `Cross-Origin-Opener-Policy: same-origin`, `Cross-Origin-Resource-Policy: same-origin` y `Cross-Origin-Embedder-Policy: require-corp` (ZAP 10063 y 90004).

**[SPEC]**
COEP `require-corp` es seguro porque esta política solo permite subrecursos del mismo origen (más `data:` y `blob:`). Si se agrega un origen externo a la CSP (por ejemplo, una CDN de fuentes o imágenes), ese recurso tiene que enviar CORP o cargarse con CORS. Si no, COEP lo bloquea.

## 3. Verificar

**[SPEC]**
1. `pnpm test:web` incluye las pruebas de la política y del proxy.
2. Compilá y arrancá la web en modo producción con un issuer accesible. Para un ensayo local sin Keycloak alcanza con un servidor que publique el documento de descubrimiento OIDC.
3. Ejecutá `node scripts/security/csp-browser-check.mjs --click-login <web>/login <web>/robots.txt "<web>/api/auth/error?error=Configuration"`. El script usa Chrome sin interfaz, por CDP, y falla si una página de la aplicación tiene violaciones, no hidrata o ejecuta el manejador inline o el `eval` inyectados.
4. En el DAST, 10038 está en `FAIL` en `.zap/rules.tsv`: una página sin política detiene el trabajo.

**[?]**
No se recorrieron las páginas privadas con una sesión real de Keycloak. Comparten layout y proxy con `/login`. Repetir el script con sesión en el stack de despliegue antes de cerrar la alerta, y lanzar el DAST sobre la rama antes de integrarla.

## 4. Historial de cambios

**[NOTE]**
- 1.1.0 · COEP `require-corp` en Caddy y su dependencia de una CSP del mismo origen.
- 1.0.0 · Política con nonce, páginas de Auth.js, 404 propia y comprobación en navegador.
