import { randomUUID } from "node:crypto";
import {
  getServerAccessToken,
  AuthenticationRequiredError,
} from "@/lib/server/auth-token";

const REQUEST_TIMEOUT_MS = 10_000;

type RouteDefinition = {
  method: "GET" | "POST";
  scope: "accounts:read" | "transfers:write";
  gatewayPath: (segments: string[]) => string;
};

const routes: RouteDefinition[] = [
  {
    method: "GET",
    scope: "accounts:read",
    gatewayPath: () => "/api/queries/accounts",
  },
  {
    method: "GET",
    scope: "accounts:read",
    gatewayPath: ([id]) =>
      `/api/queries/accounts/${encodeURIComponent(id)}/balance`,
  },
  {
    method: "GET",
    scope: "accounts:read",
    gatewayPath: ([id]) =>
      `/api/queries/accounts/${encodeURIComponent(id)}/movements`,
  },
  {
    method: "POST",
    scope: "transfers:write",
    gatewayPath: () => "/api/transfers",
  },
];

function routeFor(method: string, path: string[]) {
  return routes.find((route) => {
    if (route.method !== method) return false;
    if (path.length === 1 && path[0] === "accounts") return true;
    if (path.length === 3 && path[0] === "accounts") {
      return path[2] === "balance" || path[2] === "movements";
    }
    return path.length === 1 && path[0] === "transfers";
  });
}

function errorResponse(status: 401 | 403 | 404 | 500 | 502 | 504) {
  const headers = new Headers({ "Cache-Control": "no-store" });
  if (status === 401) headers.set("WWW-Authenticate", "Bearer");
  return Response.json(
    {
      error:
        status === 401
          ? "authentication_required"
          : status === 404
            ? "not_found"
            : "request_failed",
    },
    { status, headers },
  );
}

async function handle(request: Request, path: string[]) {
  const route = routeFor(request.method, path);
  if (!route) return errorResponse(404);

  let accessToken: string;
  try {
    accessToken = await getServerAccessToken();
  } catch (error) {
    if (error instanceof AuthenticationRequiredError) return errorResponse(401);
    return errorResponse(500);
  }

  const gatewayUrl = process.env.BACKEND_GATEWAY_URL;
  if (!gatewayUrl) return errorResponse(500);

  const target = new URL(
    route.gatewayPath(path.slice(1)),
    `${gatewayUrl.replace(/\/$/, "")}/`,
  );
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
    if (request.method === "POST")
      headers.set("Content-Type", "application/json");

    const response = await fetch(target, {
      method: request.method,
      headers,
      body: request.method === "POST" ? await request.text() : undefined,
      cache: "no-store",
      signal: controller.signal,
    });

    if (response.status === 401) return errorResponse(401);
    if (response.status === 403) return errorResponse(403);
    if (response.status >= 500) return errorResponse(502);
    if (!response.ok) return errorResponse(500);

    const responseHeaders = new Headers({ "Cache-Control": "no-store" });
    const contentType = response.headers.get("content-type");
    if (contentType) responseHeaders.set("Content-Type", contentType);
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
