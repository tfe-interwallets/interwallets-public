/**
 * Browser-side client for the Next BFF (`app/api/bff/[...path]/route.ts`).
 *
 * Every data call of the private screens goes UI → `/api/bff/*` → api-gateway → service.
 * Integración 3: Billeteras (consent-service) and Saldos/Movimientos (query-service) are real; Transferencias
 * still answers the in-memory mock of transfer-service.
 */
export class BffError extends Error {
  constructor(
    readonly status: number,
    readonly code: string | undefined,
  ) {
    super(`BFF request failed with status ${status}.`);
    this.name = "BffError";
  }
}

type BffRequest = {
  method?: "GET" | "POST" | "DELETE";
  body?: unknown;
  headers?: Record<string, string>;
  signal?: AbortSignal;
};

/*
 * [BUG corregido] Sesión vencida a los ~5 min: Keycloak emite access tokens de 300 s
 * (`accessTokenLifespan`). El BFF lee el token desde la cookie con `getToken()`, que NO ejecuta el
 * callback `jwt` de lib/access/auth.ts, así que nunca se renovaba y todas las llamadas daban 401 sin
 * sacar al usuario. Ahora, ante un 401, se pide `/api/auth/session`: ese endpoint de Auth.js sí corre
 * el callback `jwt`, renueva con el refresh token y reescribe la cookie. Se reintenta una sola vez; si
 * la sesión no se puede renovar, se cierra la sesión.
 */
type SessionPayload = { user?: unknown; error?: string } | null;

let pendingRefresh: Promise<boolean> | undefined;

/** Renews the session cookie through Auth.js. Concurrent 401s share one refresh. */
function refreshSession(): Promise<boolean> {
  pendingRefresh ??= fetch("/api/auth/session", { cache: "no-store" })
    .then(async (response) => {
      if (!response.ok) return false;
      const session = (await response.json().catch(() => null)) as SessionPayload;
      return Boolean(session?.user) && !session?.error;
    })
    .catch(() => false)
    .finally(() => {
      pendingRefresh = undefined;
    });
  return pendingRefresh;
}

let expiring = false;

/** Ends the Next and Keycloak sessions and sends the user to the login. */
async function endExpiredSession() {
  if (expiring || typeof window === "undefined") return;
  expiring = true;
  const { signOut } = await import("@/lib/access/sign-out");
  await signOut();
}

function send(
  path: string,
  { method = "GET", body, headers, signal }: BffRequest,
) {
  return fetch(`/api/bff/${path}`, {
    method,
    cache: "no-store",
    redirect: "error",
    headers: {
      ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      ...headers,
    },
    body: body === undefined ? undefined : JSON.stringify(body),
    signal,
  });
}

export async function bffFetch<T>(
  path: string,
  request: BffRequest = {},
): Promise<T> {
  let response = await send(path, request);
  if (response.status === 401) {
    if (await refreshSession()) response = await send(path, request);
    if (response.status === 401) void endExpiredSession();
  }
  if (!response.ok) {
    // The BFF always answers `{ error: "<code>" }` on failure (see the error table in route.ts).
    const payload = (await response.json().catch(() => null)) as {
      error?: string;
    } | null;
    throw new BffError(response.status, payload?.error);
  }
  return (await response.json()) as T;
}
