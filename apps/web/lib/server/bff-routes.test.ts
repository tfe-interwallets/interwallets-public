import { describe, expect, it } from "vitest";
import { resolveBffRoute } from "./bff-routes";

describe("BFF routes", () => {
  it("maps every allowlisted route to its own gateway path", () => {
    expect(resolveBffRoute("GET", ["accounts"])).toBe("/api/queries/accounts");
    expect(resolveBffRoute("GET", ["accounts", "sauce-main", "balance"])).toBe(
      "/api/queries/accounts/sauce-main/balance",
    );
    expect(
      resolveBffRoute("GET", ["accounts", "sauce-main", "movements"]),
    ).toBe("/api/queries/accounts/sauce-main/movements");
    expect(resolveBffRoute("GET", ["balances"])).toBe("/api/queries/balances");
    expect(resolveBffRoute("GET", ["movements"])).toBe(
      "/api/queries/movements",
    );
    expect(resolveBffRoute("GET", ["transfers"])).toBe("/api/transfers");
    expect(resolveBffRoute("POST", ["transfers"])).toBe("/api/transfers");
    expect(resolveBffRoute("POST", ["transfers", "IW-1", "check"])).toBe(
      "/api/transfers/IW-1/check",
    );
    expect(resolveBffRoute("GET", ["providers"])).toBe(
      "/api/consent/providers",
    );
    expect(resolveBffRoute("POST", ["providers", "sim-a", "link"])).toBe(
      "/api/consent/providers/sim-a/link",
    );
    expect(resolveBffRoute("DELETE", ["providers", "sim-a", "link"])).toBe(
      "/api/consent/providers/sim-a/link",
    );
    expect(
      resolveBffRoute("POST", ["providers", "sim-b", "link", "renew"]),
    ).toBe("/api/consent/providers/sim-b/link/renew");
  });

  it("does not fall back to another route with the same method (former bug)", () => {
    expect(resolveBffRoute("POST", ["accounts"])).toBeUndefined();
    expect(resolveBffRoute("GET", ["accounts", "x", "other"])).toBeUndefined();
    expect(
      resolveBffRoute("GET", ["transfers", "IW-1", "check"]),
    ).toBeUndefined();
  });

  it("rejects invalid provider ids, the former mock routes, and encodes path parameters", () => {
    expect(
      resolveBffRoute("POST", ["providers", "../x", "link"]),
    ).toBeUndefined();
    expect(resolveBffRoute("DELETE", ["providers", "sim-a"])).toBeUndefined();
    expect(resolveBffRoute("GET", ["wallets"])).toBeUndefined();
    expect(resolveBffRoute("GET", ["accounts", "a/b", "balance"])).toBe(
      "/api/queries/accounts/a%2Fb/balance",
    );
  });
});
