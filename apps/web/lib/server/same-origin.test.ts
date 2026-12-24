import { afterEach, describe, expect, it, vi } from "vitest";
import { isSameOriginRequest } from "./same-origin";

function request(method: string, headers: Record<string, string> = {}) {
  return new Request("http://web:3000/api/bff/transfers", { method, headers });
}

afterEach(() => {
  vi.unstubAllEnvs();
});

describe("isSameOriginRequest", () => {
  it.each(["GET", "HEAD", "OPTIONS"])("never blocks %s", (method) => {
    expect(
      isSameOriginRequest(
        request(method, {
          origin: "https://evil.example",
          "sec-fetch-site": "cross-site",
        }),
      ),
    ).toBe(true);
  });

  it("accepts a same-origin browser request behind the proxy", () => {
    expect(
      isSameOriginRequest(
        request("POST", {
          origin: "https://app.example.test",
          host: "web:3443",
          "x-forwarded-host": "app.example.test",
          "sec-fetch-site": "same-origin",
        }),
      ),
    ).toBe(true);
  });

  it("accepts the origin configured in AUTH_URL", () => {
    vi.stubEnv("AUTH_URL", "https://app.example.test");
    expect(
      isSameOriginRequest(
        request("POST", {
          origin: "https://app.example.test",
          host: "web:3443",
        }),
      ),
    ).toBe(true);
  });

  it.each([
    ["cross-site", "https://evil.example"],
    ["same-site", "https://auth.example.test"],
    ["none", "https://app.example.test"],
  ])("rejects Sec-Fetch-Site %s", (site, origin) => {
    expect(
      isSameOriginRequest(
        request("POST", {
          origin,
          "x-forwarded-host": "app.example.test",
          "sec-fetch-site": site,
        }),
      ),
    ).toBe(false);
  });

  it.each(["POST", "DELETE"])("rejects %s from a foreign Origin", (method) => {
    expect(
      isSameOriginRequest(
        request(method, {
          origin: "https://evil.example",
          "x-forwarded-host": "app.example.test",
        }),
      ),
    ).toBe(false);
  });

  it("rejects a sibling subdomain such as the Keycloak host", () => {
    expect(
      isSameOriginRequest(
        request("POST", {
          origin: "https://auth.example.test",
          "x-forwarded-host": "app.example.test",
        }),
      ),
    ).toBe(false);
  });

  it.each(["null", "not a url"])("rejects the opaque Origin %s", (origin) => {
    expect(
      isSameOriginRequest(
        request("POST", { origin, "x-forwarded-host": "app.example.test" }),
      ),
    ).toBe(false);
  });

  it("uses the first X-Forwarded-Host when a proxy chain appends values", () => {
    expect(
      isSameOriginRequest(
        request("POST", {
          origin: "https://app.example.test",
          "x-forwarded-host": "app.example.test, caddy",
        }),
      ),
    ).toBe(true);
  });

  it("allows a request without browser origin headers", () => {
    expect(isSameOriginRequest(request("POST"))).toBe(true);
  });
});
