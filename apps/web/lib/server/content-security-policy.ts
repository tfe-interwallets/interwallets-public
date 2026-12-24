/**
 * Content Security Policy of the web (ZAP 10038, ASVS 3.4.3).
 *
 * Scripts are allowed only with the per-request nonce that proxy.ts generates; Next.js reads it
 * from the request's CSP header and applies it to its own scripts and inline styles
 * (node_modules/next/dist/docs/01-app/02-guides/content-security-policy.md). `'strict-dynamic'`
 * lets those scripts load the app's chunks. A nonce needs dynamic rendering, so the root layout
 * waits for the request (`connection()`).
 *
 * - `style-src-attr 'unsafe-inline'`: React and next/image render `style="…"` attributes, which
 *   cannot carry a nonce. `<style>` and `<link>` elements still need the nonce or `'self'`.
 * - `form-action`: the Server Action that starts the login may redirect to Keycloak, and
 *   browsers apply `form-action` to the redirect of a form submission.
 * - `connect-src 'self'`: the browser only calls the BFF (`/api/bff/*`) and Auth.js on the same
 *   origin. The API gateway and Keycloak's token endpoint are reached by the server.
 * - Development adds `'unsafe-eval'` (React debugging) and inline styles (dev overlay), and
 *   drops `upgrade-insecure-requests` so `http://localhost` keeps working.
 */
export interface ContentSecurityPolicyOptions {
  nonce: string;
  development?: boolean;
  /** Keycloak issuer URL (AUTH_KEYCLOAK_ISSUER); only its origin is used. */
  authIssuer?: string;
}

function originOf(url: string | undefined): string | null {
  if (!url) return null;
  try {
    const { origin } = new URL(url);
    return origin === "null" ? null : origin;
  } catch {
    return null;
  }
}

export function buildContentSecurityPolicy({
  nonce,
  development = false,
  authIssuer,
}: ContentSecurityPolicyOptions): string {
  const nonceSource = `'nonce-${nonce}'`;
  const authOrigin = originOf(authIssuer);

  const directives: [string, ...string[]][] = [
    ["default-src", "'self'"],
    [
      "script-src",
      "'self'",
      nonceSource,
      "'strict-dynamic'",
      ...(development ? ["'unsafe-eval'"] : []),
    ],
    development
      ? ["style-src", "'self'", "'unsafe-inline'"]
      : ["style-src", "'self'", nonceSource],
    ["style-src-attr", "'unsafe-inline'"],
    ["img-src", "'self'", "blob:", "data:"],
    ["font-src", "'self'"],
    ["connect-src", "'self'"],
    ["worker-src", "'self'"],
    ["manifest-src", "'self'"],
    ["object-src", "'none'"],
    ["base-uri", "'self'"],
    ["form-action", "'self'", ...(authOrigin ? [authOrigin] : [])],
    ["frame-ancestors", "'none'"],
  ];
  if (!development) directives.push(["upgrade-insecure-requests"]);

  return directives.map((directive) => directive.join(" ")).join("; ");
}

/**
 * Policy for Auth.js's own HTML pages (`/api/auth/error`, `/api/auth/signout`). They are rendered
 * by @auth/core with an inline `<style>` and no scripts, outside the React tree, so they cannot
 * use the nonce: scripts stay forbidden and only inline styles are allowed.
 */
export function buildAuthPagesContentSecurityPolicy({
  authIssuer,
}: Pick<ContentSecurityPolicyOptions, "authIssuer">): string {
  const authOrigin = originOf(authIssuer);
  return [
    "default-src 'none'",
    "style-src 'unsafe-inline'",
    "img-src 'self' data:",
    ["form-action", "'self'", ...(authOrigin ? [authOrigin] : [])].join(" "),
    "base-uri 'none'",
    "frame-ancestors 'none'",
  ].join("; ");
}

/** 128 random bits, base64: unpredictable and unique per request. */
export function createNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return btoa(String.fromCharCode(...bytes));
}
