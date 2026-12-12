import { describe, expect, it } from "vitest";
import { exampleBalanceSnapshot } from "./example-balances";
import {
  formatInstant,
  recoveredProviders,
  summarizeBalances,
  type BalanceSnapshot,
} from "./types";

const down: BalanceSnapshot = {
  ...exampleBalanceSnapshot,
  providers: exampleBalanceSnapshot.providers.map((provider) =>
    provider.providerId === "sim-b"
      ? {
          ...provider,
          status: "unavailable",
          accounts: provider.accounts.map((account) => ({
            ...account,
            cents: null,
          })),
        }
      : provider,
  ),
  totals: [
    {
      currency: "ARS",
      balanceType: "AVAILABLE",
      cents: 125_075,
      complete: true,
    },
    {
      currency: "USD",
      balanceType: "AVAILABLE",
      cents: 48_000,
      complete: false,
    },
  ],
};

describe("summarizeBalances", () => {
  it("counts every provider when all answered", () => {
    const summary = summarizeBalances(exampleBalanceSnapshot);
    expect(summary).toMatchObject({ included: 2, expected: 2, complete: true });
    expect(summary.unavailable).toEqual([]);
    expect(summary.totals).toHaveLength(3);
  });

  it("marks the query partial when a provider did not answer", () => {
    const summary = summarizeBalances(down);
    expect(summary).toMatchObject({
      included: 1,
      expected: 2,
      complete: false,
    });
    expect(summary.unavailable.map(({ providerId }) => providerId)).toEqual([
      "sim-b",
    ]);
  });

  it("is empty without a snapshot", () => {
    expect(summarizeBalances(null)).toMatchObject({
      included: 0,
      expected: 0,
      totals: [],
    });
  });
});

describe("recoveredProviders", () => {
  it("lists the providers that answer again", () => {
    expect(
      recoveredProviders(down, exampleBalanceSnapshot).map(
        ({ providerId }) => providerId,
      ),
    ).toEqual(["sim-b"]);
  });

  it("is empty on the first load or when nothing changed", () => {
    expect(recoveredProviders(null, exampleBalanceSnapshot)).toEqual([]);
    expect(recoveredProviders(down, down)).toEqual([]);
  });
});

describe("formatInstant", () => {
  const now = new Date("2026-12-01T22:00:00Z"); // 19:00 in Buenos Aires

  it("says «Hoy» for the same day in Buenos Aires", () => {
    expect(formatInstant("2026-12-01T18:55:00-03:00", now)).toBe("Hoy, 18:55");
  });

  it("shows the date for another day", () => {
    expect(formatInstant("2026-02-01T07:15:00-03:00", now)).toMatch(
      /^1 feb 2026, 07:15$/,
    );
  });
});
