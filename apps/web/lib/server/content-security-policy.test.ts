import { describe, expect, it } from "vitest";
import {
  buildAuthPagesContentSecurityPolicy,
  buildContentSecurityPolicy,
  createNonce,
} from "./content-security-policy";

function directives(policy: string) {
  return new Map(
    policy.split("; ").map((entry) => {
      const [name, ...values] = entry.split(" ");
      return [name, values] as const;
    }),
  );
}

describe("buildContentSecurityPolicy", () => {
  const issuer = "https://auth.example.test/realms/interwallets";

  it("only runs scripts that carry the request nonce in production", () => {
    const policy = directives(
      buildContentSecurityPolicy({ nonce: "abc", authIssuer: issuer }),
    );
    expect(policy.get("script-src")).toEqual([
      "'self'",
      "'nonce-abc'",
      "'strict-dynamic'",
    ]);
    expect(policy.get("style-src")).toEqual(["'self'", "'nonce-abc'"]);
    expect(policy.get("object-src")).toEqual(["'none'"]);
    expect(policy.get("base-uri")).toEqual(["'self'"]);
    expect(policy.get("frame-ancestors")).toEqual(["'none'"]);
    expect(policy.has("upgrade-insecure-requests")).toBe(true);
  });

  it("never allows inline or evaluated scripts in production", () => {
    const policy = buildContentSecurityPolicy({
      nonce: "abc",
      authIssuer: issuer,
    });
    const scripts = directives(policy).get("script-src") ?? [];
    expect(scripts).not.toContain("'unsafe-inline'");
    expect(scripts).not.toContain("'unsafe-eval'");
  });

  it("lets the login form redirect only to the Keycloak origin", () => {
    const policy = directives(
      buildContentSecurityPolicy({ nonce: "abc", authIssuer: issuer }),
    );
    expect(policy.get("form-action")).toEqual([
      "'self'",
      "https://auth.example.test",
    ]);
    expect(policy.get("connect-src")).toEqual(["'self'"]);
  });

  // "mailto:" parses but has an opaque origin, which URL reports as the string "null".
  it.each([undefined, "", "not a url", "mailto:admin@example.test"])(
    "keeps form-action on the same origin when the issuer is %s",
    (authIssuer) => {
      const policy = directives(
        buildContentSecurityPolicy({ nonce: "abc", authIssuer }),
      );
      expect(policy.get("form-action")).toEqual(["'self'"]);
    },
  );

  it("relaxes only what Next.js needs in development", () => {
    const policy = directives(
      buildContentSecurityPolicy({ nonce: "abc", development: true }),
    );
    expect(policy.get("script-src")).toContain("'unsafe-eval'");
    expect(policy.get("style-src")).toEqual(["'self'", "'unsafe-inline'"]);
    expect(policy.has("upgrade-insecure-requests")).toBe(false);
  });
});

describe("createNonce", () => {
  it("creates a different 128-bit base64 value each time", () => {
    const nonces = new Set(Array.from({ length: 50 }, createNonce));
    expect(nonces.size).toBe(50);
    for (const nonce of nonces) {
      expect(nonce).toMatch(/^[A-Za-z0-9+/]{22}==$/);
    }
  });
});

describe("buildAuthPagesContentSecurityPolicy", () => {
  it("forbids every script and only allows the page's inline style", () => {
    const policy = directives(
      buildAuthPagesContentSecurityPolicy({
        authIssuer: "https://auth.example.test/realms/interwallets",
      }),
    );
    expect(policy.get("default-src")).toEqual(["'none'"]);
    expect(policy.has("script-src")).toBe(false);
    expect(policy.get("style-src")).toEqual(["'unsafe-inline'"]);
    expect(policy.get("form-action")).toEqual([
      "'self'",
      "https://auth.example.test",
    ]);
    expect(policy.get("frame-ancestors")).toEqual(["'none'"]);
  });
});

describe("buildAuthPagesContentSecurityPolicy without a Keycloak issuer", () => {
  it.each([undefined, "not a url"])(
    "keeps form-action on the same origin when the issuer is %s",
    (authIssuer) => {
      const policy = directives(
        buildAuthPagesContentSecurityPolicy({ authIssuer }),
      );
      expect(policy.get("form-action")).toEqual(["'self'"]);
      expect(policy.has("script-src")).toBe(false);
    },
  );
});
