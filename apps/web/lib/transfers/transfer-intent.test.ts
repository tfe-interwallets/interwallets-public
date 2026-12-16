import { describe, expect, it } from "vitest";
import { readPending, eligible, centsFromInput } from "./transfer-intent";
import { resolveBffRoute } from "@/lib/server/bff-routes";

describe("keepsKeyOnLostResponse", () => {
  it("restores the reviewed data only for its owner", () => {
    const saved = {
      owner: "u",
      key: "k",
      intent: {
        intentId: "i",
        account: "a",
        destination: "b",
        cents: 100,
        currency: "ARS",
        expiresAt: "2026-12-15T00:00:00Z",
      },
    };
    expect(readPending(JSON.stringify(saved), "u")).toEqual(saved);
    expect(readPending(JSON.stringify(saved), "v")).toBeNull();
    expect(readPending("{", "u")).toBeNull();
  });
  it("restricts destinations to a different account in the same currency", () => {
    const source = {
      id: "a",
      currency: "EUR",
      providerCode: "sim-a",
      maskedRef: "1234",
    };
    expect(
      eligible([source, { ...source, id: "b", currency: "ARS" }], source.id),
    ).toEqual([]);
    expect(centsFromInput("0,29")).toBe(29);
    expect(centsFromInput("1.001")).toBeNull();
  });
  it("allows only the documented methods", () => {
    expect(resolveBffRoute("POST", ["transfers", "intents"])).toBe(
      "/api/transfers/intents",
    );
    expect(resolveBffRoute("GET", ["transfers", "intents"])).toBeUndefined();
    expect(resolveBffRoute("GET", ["transfers", "accounts"])).toBe(
      "/api/transfers/accounts",
    );
  });
});
