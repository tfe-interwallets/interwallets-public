import { afterEach, describe, expect, it, vi } from "vitest";
import { NextRequest } from "next/server";
import { config, proxy } from "./proxy";

afterEach(() => {
  vi.unstubAllEnvs();
});

function nonceOf(policy: string | null) {
  return policy?.match(/'nonce-([^']+)'/)?.[1];
}

describe("proxy (CSP)", () => {
  it("sends the same nonce to the renderer and the browser", () => {
    vi.stubEnv("NODE_ENV", "production");
    vi.stubEnv(
      "AUTH_KEYCLOAK_ISSUER",
      "https://auth.example.test/realms/interwallets",
    );
    const response = proxy(new NextRequest("https://app.example.test/login"));

    const policy = response.headers.get("Content-Security-Policy");
    const nonce = nonceOf(policy);
    expect(nonce).toBeTruthy();
    expect(policy).toContain("form-action 'self' https://auth.example.test");
    // NextResponse.next({ request }) forwards overridden request headers with this prefix.
    expect(
      response.headers.get("x-middleware-request-content-security-policy"),
    ).toBe(policy);
    expect(response.headers.get("x-middleware-request-x-nonce")).toBe(nonce);
  });

  it("uses a fresh nonce for every request", () => {
    const first = proxy(new NextRequest("https://app.example.test/balances"));
    const second = proxy(new NextRequest("https://app.example.test/balances"));
    expect(nonceOf(first.headers.get("Content-Security-Policy"))).not.toBe(
      nonceOf(second.headers.get("Content-Security-Policy")),
    );
  });

  it("covers pages and 404s but not API routes, Next static files or prefetches", () => {
    const [matcher] = config.matcher as [
      { source: string; missing: { key: string }[] },
      string,
    ];
    const pattern = new RegExp(`^${matcher.source}$`);
    for (const path of [
      "/login",
      "/balances",
      "/transfers",
      "/",
      "/robots.txt",
      "/brand/03-access-wordmark.svg",
    ]) {
      expect(pattern.test(path), path).toBe(true);
    }
    for (const path of [
      "/api/bff/transfers",
      "/api/auth/session",
      "/_next/static/chunks/app.js",
      "/_next/image",
    ]) {
      expect(pattern.test(path), path).toBe(false);
    }
    expect(matcher.missing.map((entry) => entry.key)).toEqual([
      "next-router-prefetch",
      "purpose",
    ]);
  });

  it("gives Auth.js pages a static policy without scripts", () => {
    vi.stubEnv(
      "AUTH_KEYCLOAK_ISSUER",
      "https://auth.example.test/realms/interwallets",
    );
    const response = proxy(
      new NextRequest(
        "https://app.example.test/api/auth/error?error=Configuration",
      ),
    );
    const policy = response.headers.get("Content-Security-Policy");
    expect(policy).toContain("default-src 'none'");
    expect(policy).toContain("form-action 'self' https://auth.example.test");
    expect(policy).not.toContain("script-src");
    expect(nonceOf(policy)).toBeUndefined();
    expect(response.headers.get("x-middleware-request-x-nonce")).toBeNull();
    expect(config.matcher).toContain("/api/auth/:path*");
  });
});
