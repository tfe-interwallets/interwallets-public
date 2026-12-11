/**
 * Browser-side client for the Next BFF (`app/api/bff/[...path]/route.ts`).
 *
 * Integración 1: every data call of the private screens goes UI → `/api/bff/*` → api-gateway → service.
 * The services answer in-memory, non-persistent mock data (happy path only).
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
  method?: "GET" | "POST";
  body?: unknown;
  headers?: Record<string, string>;
  signal?: AbortSignal;
};

export async function bffFetch<T>(
  path: string,
  { method = "GET", body, headers, signal }: BffRequest = {},
): Promise<T> {
  const response = await fetch(`/api/bff/${path}`, {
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
  if (!response.ok) {
    // The BFF always answers `{ error: "<code>" }` on failure (see the error table in route.ts).
    const payload = (await response.json().catch(() => null)) as {
      error?: string;
    } | null;
    throw new BffError(response.status, payload?.error);
  }
  return (await response.json()) as T;
}
