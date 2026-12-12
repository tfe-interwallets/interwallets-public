import { describe, expect, it } from "vitest";
import { exampleBalanceSnapshot } from "../balances/example-balances";
import {
  accountBalance,
  operationFor,
  providerUnavailable,
  visibleProviders,
  type WalletView,
} from "./types";

const view: WalletView = {
  providers: [
    {
      id: "sim-a",
      name: "Simulador A",
      status: "linked",
      scope: "READ",
      expiresAt: "2027-03-12T10:00:00Z",
      accounts: [
        {
          id: "00000000-0000-4000-8000-00000000a001",
          currency: "ARS",
          maskedRef: "****0001",
        },
      ],
    },
    {
      id: "sim-b",
      name: "Simulador B",
      status: "not_linked",
      scope: null,
      expiresAt: null,
      accounts: [],
    },
  ],
  unavailable: [],
  balances: {
    ...exampleBalanceSnapshot,
    providers: exampleBalanceSnapshot.providers.map((provider) =>
      provider.providerId === "sim-b"
        ? { ...provider, status: "unavailable" }
        : provider,
    ),
  },
};

describe("wallet view helpers", () => {
  it("shows cards only for providers linked at some point", () => {
    expect(visibleProviders(view).map(({ id }) => id)).toEqual(["sim-a"]);
  });

  it("joins the balance of query-service by account id", () => {
    expect(
      accountBalance(view, "00000000-0000-4000-8000-00000000a001"),
    ).toMatchObject({ cents: 125_075, currency: "ARS" });
    expect(accountBalance(view, "unknown")).toBeUndefined();
    expect(
      accountBalance({ ...view, balances: null }, "anything"),
    ).toBeUndefined();
  });

  it("marks a provider unavailable when consent or query says so", () => {
    expect(providerUnavailable(view, "sim-a")).toBe(false);
    expect(providerUnavailable(view, "sim-b")).toBe(true);
    expect(
      providerUnavailable({ ...view, unavailable: ["sim-a"] }, "sim-a"),
    ).toBe(true);
  });

  it("renews an expired consent and links in any other status", () => {
    expect(operationFor("expired")).toBe("renew");
    expect(operationFor("revoked")).toBe("link");
    expect(operationFor("not_linked")).toBe("link");
  });
});
