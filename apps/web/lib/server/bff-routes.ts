/**
 * Allowlist of BFF routes: `/api/bff/<path>` → api-gateway path.
 *
 * [BUG corregido] Integración 1: el `routeFor` anterior validaba la forma del path pero devolvía la
 * PRIMERA ruta con el mismo método, sin mirar a qué ruta correspondía. Así,
 * `GET accounts/:id/balance` y `GET accounts/:id/movements` terminaban en `/api/queries/accounts`,
 * y `POST accounts` se reenviaba a `/api/transfers`. Ahora cada ruta se compara contra su propio patrón.
 *
 * [SCOPE eliminado] Las rutas tenían un campo `scope` que el BFF nunca verificaba. Se quitó para no dar
 * una falsa sensación de control: la autorización real la aplica cada servicio con `@PreAuthorize`
 * sobre el JWT de Keycloak. Referencia de lo que exige cada ruta:
 *   - lecturas (GET)                → scope `accounts:read`
 *   - POST transfers / check        → scope `transfers:write`
 *   - POST/DELETE providers/:id/link, POST providers/:id/link/renew → rol `wallet-user`
 *     (vincular con alcance TRANSFER exige además `transfers:write`)
 *
 * Integración 3: Billeteras usa la API persistente de consent-service (`/api/consent/providers`) y Saldos /
 * Movimientos el contrato v2 de query-service. Transferencias sigue contra el mock en memoria de transfer-service.
 */

type Method = "GET" | "POST" | "DELETE";
type Params = Record<string, string>;

export type BffRoute = {
  method: Method;
  /** Path segments after `/api/bff`; `:name` captures a segment as a parameter. */
  pattern: string[];
  /** Optional extra validation of the captured parameters. */
  validate?: (params: Params) => boolean;
  gatewayPath: (params: Params) => string;
};

// [MOCK-DEMO-INACTIVO] Integración 1 — operaciones del mock de billeteras de consent-service (/api/consents/wallets).
// const walletOperations = new Set(["link", "revoke", "reactivate"]);
const segment = encodeURIComponent;
/** Provider codes of consent-service (`sim-a`, `sim-b`…). */
const providerId = /^[a-z0-9-]{1,32}$/;
const validProvider = ({ id }: Params) => providerId.test(id ?? "");

export const bffRoutes: BffRoute[] = [
  {
    method: "GET",
    pattern: ["accounts"],
    gatewayPath: () => "/api/queries/accounts",
  },
  {
    // Not consumed by the UI yet (it uses the aggregated `balances`).
    method: "GET",
    pattern: ["accounts", ":id", "balance"],
    gatewayPath: ({ id }) => `/api/queries/accounts/${segment(id)}/balance`,
  },
  {
    // Not consumed by the UI yet (it uses the aggregated `movements`).
    method: "GET",
    pattern: ["accounts", ":id", "movements"],
    gatewayPath: ({ id }) => `/api/queries/accounts/${segment(id)}/movements`,
  },
  {
    method: "GET",
    pattern: ["balances"],
    gatewayPath: () => "/api/queries/balances",
  },
  {
    method: "GET",
    pattern: ["movements"],
    gatewayPath: () => "/api/queries/movements",
  },
  {
    method: "GET",
    pattern: ["transfers"],
    gatewayPath: () => "/api/transfers",
  },
  {
    method: "POST",
    pattern: ["transfers"],
    gatewayPath: () => "/api/transfers",
  },
  {
    method: "POST",
    pattern: ["transfers", ":id", "check"],
    gatewayPath: ({ id }) => `/api/transfers/${segment(id)}/check`,
  },
  {
    method: "GET",
    pattern: ["providers"],
    gatewayPath: () => "/api/consent/providers",
  },
  {
    method: "POST",
    pattern: ["providers", ":id", "link"],
    validate: validProvider,
    gatewayPath: ({ id }) => `/api/consent/providers/${segment(id)}/link`,
  },
  {
    method: "DELETE",
    pattern: ["providers", ":id", "link"],
    validate: validProvider,
    gatewayPath: ({ id }) => `/api/consent/providers/${segment(id)}/link`,
  },
  {
    method: "POST",
    pattern: ["providers", ":id", "link", "renew"],
    validate: validProvider,
    gatewayPath: ({ id }) => `/api/consent/providers/${segment(id)}/link/renew`,
  },
  // [MOCK-DEMO-INACTIVO] Integración 1 — mock de billeteras de consent-service (CONSENT_MOCK_ENABLED).
  // {
  //   method: "GET",
  //   pattern: ["wallets"],
  //   gatewayPath: () => "/api/consents/wallets",
  // },
  // {
  //   method: "POST",
  //   pattern: ["wallets", ":provider", ":operation"],
  //   validate: ({ operation }) => walletOperations.has(operation),
  //   gatewayPath: ({ provider, operation }) =>
  //     `/api/consents/wallets/${segment(provider)}/${operation}`,
  // },
];

function match(pattern: string[], path: string[]): Params | undefined {
  if (pattern.length !== path.length) return undefined;
  const params: Params = {};
  for (const [index, expected] of pattern.entries()) {
    const actual = path[index];
    if (!actual) return undefined;
    if (expected.startsWith(":")) params[expected.slice(1)] = actual;
    else if (expected !== actual) return undefined;
  }
  return params;
}

/** Resolves the gateway path for a BFF request, or `undefined` when the route is not allowlisted (→ 404). */
export function resolveBffRoute(method: string, path: string[]) {
  for (const route of bffRoutes) {
    if (route.method !== method) continue;
    const params = match(route.pattern, path);
    if (params && (route.validate?.(params) ?? true)) {
      return route.gatewayPath(params);
    }
  }
}
