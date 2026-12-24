/**
 * CSRF defence for the BFF route handlers (ZAP 10202, ASVS 3.5.1).
 *
 * Next.js only checks the origin of Server Actions; route handlers such as `/api/bff/*` get no
 * such check. The Auth.js session cookie is `SameSite=Lax`, so a cross-site form does not carry
 * it, but a state-changing request should not depend on a single control. This applies the same
 * rule Next uses for Server Actions: the browser's `Origin` must match the host that served the
 * page (`X-Forwarded-Host` behind Caddy, otherwise `Host`).
 *
 * - `Sec-Fetch-Site` other than `same-origin` → rejected (sent by current browsers).
 * - `Origin` present and different from the serving host or `AUTH_URL` → rejected.
 * - Neither header → allowed: it is not a browser request, so there is no ambient cookie to abuse.
 */
const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);

function hostOf(value: string | null | undefined): string | null {
  if (!value) return null;
  try {
    return new URL(value).host.toLowerCase();
  } catch {
    return null;
  }
}

function firstValue(header: string | null): string | null {
  const value = header?.split(",")[0]?.trim();
  return value ? value.toLowerCase() : null;
}

/** Hosts that may originate a state-changing request to this app. */
function allowedHosts(request: Request): Set<string> {
  const hosts = new Set<string>();
  const served =
    firstValue(request.headers.get("x-forwarded-host")) ??
    firstValue(request.headers.get("host"));
  if (served) hosts.add(served);
  const configured = hostOf(process.env.AUTH_URL);
  if (configured) hosts.add(configured);
  return hosts;
}

export function isSameOriginRequest(request: Request): boolean {
  if (SAFE_METHODS.has(request.method.toUpperCase())) return true;

  const fetchSite = request.headers.get("sec-fetch-site");
  if (fetchSite !== null && fetchSite.toLowerCase() !== "same-origin") {
    return false;
  }

  const origin = request.headers.get("origin");
  if (origin === null) return true;
  // "null" is what browsers send from sandboxed or opaque contexts.
  const originHost = hostOf(origin);
  return originHost !== null && allowedHosts(request).has(originHost);
}
