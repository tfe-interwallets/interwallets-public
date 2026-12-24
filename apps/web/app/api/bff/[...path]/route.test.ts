// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const getServerAccessToken = vi.hoisted(() => vi.fn());

vi.mock("@/lib/server/auth-token", async () => {
  const actual = await vi.importActual<
    typeof import("@/lib/server/auth-token")
  >("@/lib/server/auth-token");
  return { ...actual, getServerAccessToken };
});

import { AuthenticationRequiredError } from "@/lib/server/auth-token";
import { DELETE, GET, POST } from "./route";

const fetchMock = vi.fn();

function context(...path: string[]) {
  return { params: Promise.resolve({ path }) };
}

async function errorOf(response: Response) {
  return ((await response.json()) as { error: string }).error;
}

beforeEach(() => {
  vi.stubEnv("BACKEND_GATEWAY_URL", "http://gateway:8080/");
  vi.stubGlobal("fetch", fetchMock);
  getServerAccessToken.mockResolvedValue("access-token");
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  vi.useRealTimers();
  fetchMock.mockReset();
  getServerAccessToken.mockReset();
});

describe("BFF route", () => {
  it.each(["transfers", "transfers/intents"])(
    "only passes public rejection codes on POST %s",
    async (path) => {
      fetchMock.mockResolvedValue(
        Response.json(
          { error: "insufficient_funds", detail: "private" },
          { status: 400 },
        ),
      );
      const response = await POST(
        new Request("http://web/api/bff/" + path, { method: "POST" }),
        context(...path.split("/")),
      );
      expect(response.status).toBe(400);
      expect(response.headers.get("Cache-Control")).toBe("no-store");
      expect(await response.json()).toEqual({ error: "insufficient_funds" });
    },
  );

  it.each([
    ["transfers", '{"error":"internal_details"}'],
    ["transfers", '{"error":"constructor"}'],
    ["transfers/intents", "invalid json"],
    ["transfers/IW-1/check", '{"error":"insufficient_funds"}'],
  ])("keeps generic errors for %s with %s", async (path, body) => {
    fetchMock.mockResolvedValue(
      new Response(body, {
        status: 400,
        headers: { "Content-Type": "application/json" },
      }),
    );
    const response = await POST(
      new Request("http://web/api/bff/" + path, { method: "POST" }),
      context(...path.split("/")),
    );
    expect(await response.json()).toEqual({ error: "bad_request" });
  });

  it("answers 404 for routes outside the allowlist without calling the gateway", async () => {
    const response = await GET(
      new Request("http://web/api/bff/unknown"),
      context("unknown"),
    );

    expect(response.status).toBe(404);
    expect(await errorOf(response)).toBe("not_found");
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("answers 401 with WWW-Authenticate when there is no valid session", async () => {
    getServerAccessToken.mockRejectedValue(new AuthenticationRequiredError());

    const response = await GET(
      new Request("http://web/api/bff/accounts"),
      context("accounts"),
    );

    expect(response.status).toBe(401);
    expect(await errorOf(response)).toBe("authentication_required");
    expect(response.headers.get("WWW-Authenticate")).toBe("Bearer");
  });

  it("answers 500 when the token lookup fails for another reason", async () => {
    getServerAccessToken.mockRejectedValue(new Error("cookie decrypt failed"));

    const response = await GET(
      new Request("http://web/api/bff/accounts"),
      context("accounts"),
    );

    expect(response.status).toBe(500);
    expect(await errorOf(response)).toBe("request_failed");
  });

  it("answers 500 when BACKEND_GATEWAY_URL is not configured", async () => {
    vi.stubEnv("BACKEND_GATEWAY_URL", "");

    const response = await GET(
      new Request("http://web/api/bff/accounts"),
      context("accounts"),
    );

    expect(response.status).toBe(500);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("forwards a GET with the token, a correlation id and the query string", async () => {
    fetchMock.mockResolvedValue(
      Response.json([{ id: "a" }], {
        headers: { "Content-Type": "application/json" },
      }),
    );

    const response = await GET(
      new Request("http://web/api/bff/movements?page=2&size=10"),
      context("movements"),
    );

    expect(response.status).toBe(200);
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(response.headers.get("Content-Type")).toContain("application/json");
    expect(await response.json()).toEqual([{ id: "a" }]);

    const [target, init] = fetchMock.mock.calls[0] as [URL, RequestInit];
    expect(target.toString()).toBe(
      "http://gateway:8080/api/queries/movements?page=2&size=10",
    );
    const headers = init.headers as Headers;
    expect(headers.get("Authorization")).toBe("Bearer access-token");
    expect(headers.get("X-Correlation-Id")).toMatch(/^[0-9a-f-]{36}$/);
    expect(init.body).toBeUndefined();
  });

  it("forwards a POST body and the Idempotency-Key header", async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 201 }));

    const response = await POST(
      new Request("http://web/api/bff/transfers", {
        method: "POST",
        headers: { "Idempotency-Key": "key-1", "X-Other": "dropped" },
        body: JSON.stringify({ amount: 100 }),
      }),
      context("transfers"),
    );

    expect(response.status).toBe(201);
    expect(response.headers.get("Content-Type")).toBeNull();
    const [target, init] = fetchMock.mock.calls[0] as [URL, RequestInit];
    expect(target.toString()).toBe("http://gateway:8080/api/transfers");
    const headers = init.headers as Headers;
    expect(headers.get("Content-Type")).toBe("application/json");
    expect(headers.get("Idempotency-Key")).toBe("key-1");
    expect(headers.get("X-Other")).toBeNull();
    expect(init.body).toBe('{"amount":100}');
  });

  it("forwards the Location of a created resource (BP-09)", async () => {
    fetchMock.mockResolvedValue(
      new Response(null, {
        status: 201,
        headers: { Location: "/api/provider-links/link-1" },
      }),
    );

    const response = await POST(
      new Request("http://web/api/bff/transfers", {
        method: "POST",
        body: "{}",
      }),
      context("transfers"),
    );

    expect(response.status).toBe(201);
    expect(response.headers.get("Location")).toBe("/api/provider-links/link-1");
  });

  it("does not send an Idempotency-Key header that the browser did not send", async () => {
    fetchMock.mockResolvedValue(new Response("{}", { status: 200 }));

    await POST(
      new Request("http://web/api/bff/transfers/IW-1/check", {
        method: "POST",
        body: "",
      }),
      context("transfers", "IW-1", "check"),
    );

    const [, init] = fetchMock.mock.calls[0] as [URL, RequestInit];
    expect((init.headers as Headers).has("Idempotency-Key")).toBe(false);
  });

  it("forwards a DELETE without a body", async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }));

    const response = await DELETE(
      new Request("http://web/api/bff/providers/sim-a/link", {
        method: "DELETE",
      }),
      context("providers", "sim-a", "link"),
    );

    expect(response.status).toBe(204);
    const [target, init] = fetchMock.mock.calls[0] as [URL, RequestInit];
    expect(target.toString()).toBe(
      "http://gateway:8080/api/consent/providers/sim-a/link",
    );
    expect(init.method).toBe("DELETE");
    expect(init.body).toBeUndefined();
  });

  it.each([
    [400, 400, "bad_request"],
    [401, 401, "authentication_required"],
    [403, 403, "request_failed"],
    [404, 404, "not_found"],
    [409, 409, "conflict"],
    [422, 500, "request_failed"],
    [503, 502, "request_failed"],
  ])("maps a gateway %i to a BFF %i (%s)", async (upstream, status, code) => {
    fetchMock.mockResolvedValue(new Response("boom", { status: upstream }));

    const response = await GET(
      new Request("http://web/api/bff/accounts"),
      context("accounts"),
    );

    expect(response.status).toBe(status);
    expect(await errorOf(response)).toBe(code);
  });

  it("answers 502 when the network fails", async () => {
    fetchMock.mockRejectedValue(new TypeError("fetch failed"));

    const response = await GET(
      new Request("http://web/api/bff/accounts"),
      context("accounts"),
    );

    expect(response.status).toBe(502);
  });

  it("answers 504 when the gateway does not answer in time", async () => {
    vi.useFakeTimers();
    fetchMock.mockImplementation(
      (_target: URL, init: RequestInit) =>
        new Promise((_resolve, reject) => {
          init.signal?.addEventListener("abort", () =>
            reject(new DOMException("aborted", "AbortError")),
          );
        }),
    );

    const pending = GET(
      new Request("http://web/api/bff/accounts"),
      context("accounts"),
    );
    await vi.advanceTimersByTimeAsync(10_000);
    const response = await pending;

    expect(response.status).toBe(504);
    expect(await errorOf(response)).toBe("request_failed");
  });
});

describe("BFF route · CSRF (ZAP 10202)", () => {
  const crossSite = {
    origin: "https://evil.example",
    "x-forwarded-host": "app.example.test",
    "sec-fetch-site": "cross-site",
  };

  it.each([
    ["POST", "transfers", POST],
    ["DELETE", "providers/sim-a/link", DELETE],
  ] as const)(
    "rejects a cross-site %s before reading the session or calling the gateway",
    async (method, path, handler) => {
      const response = await handler(
        new Request("http://web/api/bff/" + path, {
          method,
          headers: crossSite,
          body: method === "POST" ? '{"amount":1}' : undefined,
        }),
        context(...path.split("/")),
      );
      expect(response.status).toBe(403);
      expect(await errorOf(response)).toBe("request_failed");
      expect(getServerAccessToken).not.toHaveBeenCalled();
      expect(fetchMock).not.toHaveBeenCalled();
    },
  );

  it("forwards a same-origin POST behind the proxy", async () => {
    fetchMock.mockResolvedValue(Response.json({ id: "IW-1" }, { status: 201 }));
    const response = await POST(
      new Request("http://web/api/bff/transfers", {
        method: "POST",
        headers: {
          origin: "https://app.example.test",
          "x-forwarded-host": "app.example.test",
          "sec-fetch-site": "same-origin",
        },
        body: "{}",
      }),
      context("transfers"),
    );
    expect(response.status).toBe(201);
    expect(fetchMock).toHaveBeenCalledOnce();
  });

  it("keeps GET available to cross-site navigation", async () => {
    fetchMock.mockResolvedValue(Response.json([]));
    const response = await GET(
      new Request("http://web/api/bff/accounts", { headers: crossSite }),
      context("accounts"),
    );
    expect(response.status).toBe(200);
  });
});
