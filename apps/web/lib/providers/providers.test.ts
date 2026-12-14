// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { describe, expect, it } from "vitest";
import { catalogFromAccounts, findAccount, lastFour } from "./account-catalog";
import { providerColor, providerInitial } from "./provider-style";

const accounts = [
  {
    accountId: "a1",
    providerId: "sim-a",
    providerName: "Simulador A",
    maskedRef: "****0001",
    currency: "ARS",
  },
  {
    accountId: "b1",
    providerId: "sim-b",
    providerName: "Simulador B",
    maskedRef: "***12345",
    currency: "USD",
  },
  {
    accountId: "a2",
    providerId: "sim-a",
    providerName: "Simulador A",
    maskedRef: "****0002",
    currency: "USD",
  },
];

describe("account catalog", () => {
  it("groups accounts by provider in order of first appearance", () => {
    const catalog = catalogFromAccounts(accounts);

    expect(catalog.map(({ id }) => id)).toEqual(["sim-a", "sim-b"]);
    expect(catalog[0].accounts).toEqual([
      { id: "a1", name: "Cuenta en ARS", lastFour: "0001", currency: "ARS" },
      { id: "a2", name: "Cuenta en USD", lastFour: "0002", currency: "USD" },
    ]);
  });

  it("finds an account with its wallet, or nothing", () => {
    const catalog = catalogFromAccounts(accounts);

    expect(findAccount(catalog, "b1")).toMatchObject({
      wallet: { id: "sim-b" },
      account: { lastFour: "2345" },
    });
    expect(findAccount(catalog, "missing")).toBeUndefined();
  });

  it("keeps the last four characters of a masked reference", () => {
    expect(lastFour("****0001")).toBe("0001");
    expect(lastFour("12")).toBe("12");
  });
});

describe("provider style", () => {
  it("uses the configured colour, or the neutral one", () => {
    expect(providerColor("sim-a")).toBe("bg-success");
    expect(providerColor("sim-b")).toBe("bg-accent");
    expect(providerColor("unknown")).toBe("bg-secondary");
  });

  it("takes the first visible letter of the name, or a question mark", () => {
    expect(providerInitial("  ñandú")).toBe("Ñ");
    expect(providerInitial("   ")).toBe("?");
  });
});
