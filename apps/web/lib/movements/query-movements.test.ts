import { describe, expect, it } from "vitest";
import { exampleMovementView } from "./example-movements";
import {
  argentinaDay,
  emptyMovementFilters,
  getMovementScope,
  matchMovements,
  today,
} from "./movement-filters";

const simA = "00000000-0000-4000-8000-00000000a001";
const simB = "00000000-0000-4000-8000-00000000b001";

describe("toMovementView", () => {
  it("builds the catalog from the accounts, grouped by provider", () => {
    expect(exampleMovementView.catalog).toEqual([
      {
        id: "sim-a",
        name: "Simulador A",
        accounts: [
          {
            id: simA,
            name: "Cuenta en ARS",
            lastFour: "0001",
            currency: "ARS",
          },
        ],
      },
      {
        id: "sim-b",
        name: "Simulador B",
        accounts: [
          {
            id: simB,
            name: "Cuenta en USD",
            lastFour: "0001",
            currency: "USD",
          },
        ],
      },
    ]);
  });

  it("keeps id, signed cents and currency of every movement", () => {
    const debit = exampleMovementView.history.movements.find(
      ({ id }) => id === "AUlvqrGA7Zoca-ZbOFoRmi8TKfwptGRUAOg_jAh-vKo",
    );
    expect(debit).toMatchObject({
      account: simA,
      kind: "debit",
      cents: -12_050,
      currency: "ARS",
    });
    expect(exampleMovementView.history.unavailableWallets).toEqual([]);
  });
});

describe("getMovementScope", () => {
  const { catalog } = exampleMovementView;

  it("selects one account by provider and last four digits", () => {
    expect(getMovementScope(catalog, "sim-b", "0001").accounts).toEqual([simB]);
  });

  it("selects every account of a provider", () => {
    const scope = getMovementScope(catalog, "sim-a", undefined);
    expect(scope.wallets).toEqual(["sim-a"]);
    expect(scope.accounts).toEqual([simA]);
  });

  it("ignores unknown providers", () => {
    const scope = getMovementScope(catalog, "sim-c", undefined);
    expect(scope.wallets).toEqual([]);
    expect(scope.accounts).toEqual([]);
  });
});

describe("movement days in Buenos Aires", () => {
  it("reads the day of a UTC instant in Argentina, not from the string", () => {
    expect(argentinaDay("2026-12-02T01:00:00Z")).toBe("2026-12-01");
    expect(argentinaDay("2026-12-02T03:00:00Z")).toBe("2026-12-02");
    expect(argentinaDay("2026-12-01T22:00:00-03:00")).toBe("2026-12-01");
  });

  it("filters a late-night movement into its Argentine day", () => {
    const history = {
      consultedAt: "2026-12-02T12:00:00Z",
      movements: [
        {
          id: "sim-a:late",
          title: "Compra",
          kind: "debit" as const,
          account: simA,
          occurredAt: "2026-12-02T01:00:00Z",
          status: "completed" as const,
          cents: -100,
          currency: "ARS",
        },
      ],
    };
    const on = (day: string) =>
      matchMovements(
        history,
        {
          ...emptyMovementFilters,
          date: { kind: "custom", from: day, to: day },
        },
        "",
      ).map(({ id }) => id);

    expect(on("2026-12-01")).toEqual(["sim-a:late"]);
    expect(on("2026-12-02")).toEqual([]);
  });

  it("uses today in Buenos Aires", () => {
    expect(today(new Date("2026-12-02T02:30:00Z"))).toBe("2026-12-01");
  });
});
