import { randomUUID } from "node:crypto";
import {
  getServerAccessToken,
  AuthenticationRequiredError,
} from "@/lib/server/auth-token";
import { resolveBffRoute } from "@/lib/server/bff-routes";
import { isSameOriginRequest } from "@/lib/server/same-origin";
import { isTransferValidationCode } from "@/lib/transfers/validation-errors";

const REQUEST_TIMEOUT_MS = 10_000;

/** Request headers forwarded to the gateway besides Authorization / correlation id. */
const FORWARDED_POST_HEADERS = ["Idempotency-Key"] as const;

/*
 * ── Error contract of the BFF (Integración 1) ──────────────────────────────────────────────
 * The browser always gets `{ "error": "<code>" }` with `Cache-Control: no-store`.
 *
 *   BFF status │ error code              │ When
 *   ───────────┼─────────────────────────┼──────────────────────────────────────────────────────
 *   400        │ bad_request             │ The service rejected the input (e.g. invalid transfer
 *              │                         │ draft or missing Idempotency-Key).
 *   400        │ allowlisted reason      │ Transfer review and confirmation only.
 *   401        │ authentication_required │ No valid Keycloak session in Next, or the gateway/service
 *              │                         │ rejected the token. Sends `WWW-Authenticate: Bearer`.
 *   403        │ request_failed          │ Token valid but lacks the scope/role the service requires,
 *              │                         │ or a POST/DELETE came from another origin (CSRF, before
 *              │                         │ the token lookup and without calling the gateway).
 *   404        │ not_found               │ Route not in the allowlist (lib/server/bff-routes.ts), or
 *              │                         │ the service did not find the resource (account, transfer).
 *   409        │ conflict                │ The service refused a state transition (e.g. revoking a
 *              │                         │ wallet that is already revoked).
 *   500        │ request_failed          │ BFF misconfigured (no BACKEND_GATEWAY_URL), token lookup
 *              │                         │ failed, or any other unexpected 4xx from the service.
 *   502        │ request_failed          │ Gateway/service answered 5xx or the network failed.
 *              │                         │ NOTE: the gateway has a 5 s circuit breaker that answers
 *              │                         │ 503 (`/fallback`) → seen here as 502.
 *   504        │ request_failed          │ The BFF gave up after REQUEST_TIMEOUT_MS (10 s).
 *
 * Before Integración 1 every 4xx other than 401/403 was collapsed into 500; 400/404/409 now pass
 * through with their own status so the UI and future scenario tests can tell them apart.
 * ─────────────────────────────────────────────────────────────────────────────────────────────
 */
type ErrorStatus = 400 | 401 | 403 | 404 | 409 | 500 | 502 | 504;

const errorCodes: Partial<Record<ErrorStatus, string>> = {
  400: "bad_request",
  401: "authentication_required",
  404: "not_found",
  409: "conflict",
};

function errorResponse(status: ErrorStatus, code?: string) {
  const headers = new Headers({ "Cache-Control": "no-store" });
  if (status === 401) headers.set("WWW-Authenticate", "Bearer");
  return Response.json(
    { error: code ?? errorCodes[status] ?? "request_failed" },
    { status, headers },
  );
}

/** Maps a non-2xx gateway status to the BFF error contract above. */
const passThroughStatuses = new Set<ErrorStatus>([400, 401, 403, 404, 409]);

function upstreamError(status: number) {
  if (passThroughStatuses.has(status as ErrorStatus)) {
    return errorResponse(status as ErrorStatus);
  }
  if (status >= 500) return errorResponse(502);
  return errorResponse(500);
}

async function handle(request: Request, path: string[]) {
  // CSRF (ZAP 10202): route handlers get no origin check from Next; see lib/server/same-origin.ts.
  if (!isSameOriginRequest(request)) return errorResponse(403);
  const gatewayPath = resolveBffRoute(request.method, path);
  if (!gatewayPath) return errorResponse(404);

  let accessToken: string;
  try {
    accessToken = await getServerAccessToken(request);
  } catch (error) {
    if (error instanceof AuthenticationRequiredError) return errorResponse(401);
    return errorResponse(500);
  }

  const gatewayUrl = process.env.BACKEND_GATEWAY_URL;
  if (!gatewayUrl) return errorResponse(500);

  const target = new URL(gatewayPath, `${gatewayUrl.replace(/\/$/, "")}/`);
  if (request.method === "GET") {
    for (const [key, value] of new URL(request.url).searchParams) {
      target.searchParams.append(key, value);
    }
  }

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    const headers = new Headers({
      Authorization: `Bearer ${accessToken}`,
      "X-Correlation-Id": randomUUID(),
    });
    if (request.method === "POST") {
      headers.set("Content-Type", "application/json");
      for (const name of FORWARDED_POST_HEADERS) {
        const value = request.headers.get(name);
        if (value) headers.set(name, value);
      }
    }

    const response = await fetch(target, {
      method: request.method,
      headers,
      body: request.method === "POST" ? await request.text() : undefined,
      cache: "no-store",
      signal: controller.signal,
    });

    if (
      request.method === "POST" &&
      response.status === 400 &&
      (gatewayPath === "/api/transfers" ||
        gatewayPath === "/api/transfers/intents")
    ) {
      const payload = await response.json().catch(() => null);
      const code = payload?.error;
      return errorResponse(
        400,
        isTransferValidationCode(code) ? code : undefined,
      );
    }
    if (!response.ok) return upstreamError(response.status);

    const responseHeaders = new Headers({ "Cache-Control": "no-store" });
    const contentType = response.headers.get("content-type");
    if (contentType) responseHeaders.set("Content-Type", contentType);
    // BP-09: consent-service answers 201 + Location when it creates a link; forward it so the browser can use it.
    const location = response.headers.get("location");
    if (location) responseHeaders.set("Location", location);
    return new Response(response.body, {
      status: response.status,
      headers: responseHeaders,
    });
  } catch (error) {
    return error instanceof DOMException && error.name === "AbortError"
      ? errorResponse(504)
      : errorResponse(502);
  } finally {
    clearTimeout(timeout);
  }
}

type RouteContext = { params: Promise<{ path: string[] }> };

export async function GET(request: Request, context: RouteContext) {
  return handle(request, (await context.params).path);
}

export async function POST(request: Request, context: RouteContext) {
  return handle(request, (await context.params).path);
}

/** Integración 3: revoke a provider link (`DELETE providers/:id/link`). No body is forwarded. */
export async function DELETE(request: Request, context: RouteContext) {
  return handle(request, (await context.params).path);
}
