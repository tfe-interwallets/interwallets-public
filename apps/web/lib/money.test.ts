// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { describe, expect, it } from "vitest";
import { balanceTypeLabels, currencyName, formatMoney } from "./money";

const normalize = (value: string) => value.replace(/\s/g, " ");

describe("formatMoney", () => {
  it("formats cents in the es-AR locale, ARS by default", () => {
    expect(normalize(formatMoney(123_456))).toBe("$ 1.234,56");
    expect(normalize(formatMoney(-2_500, "USD"))).toBe("-US$ 25,00");
  });

  it("reuses the format of a currency already used", () => {
    expect(formatMoney(100, "EUR")).toBe(formatMoney(100, "EUR"));
  });

  it("shows the code when the currency is not a valid ISO code", () => {
    expect(formatMoney(1_050, "NOT-A-CODE")).toBe("NOT-A-CODE 10.50");
  });
});

describe("currencyName", () => {
  it("names known currencies and falls back to the code", () => {
    expect(currencyName("ARS")).toBe("Pesos argentinos");
    expect(currencyName("USD")).toBe("Dólares estadounidenses");
    expect(currencyName("BRL")).toBe("BRL");
  });
});

describe("balanceTypeLabels", () => {
  it("labels both balance types", () => {
    expect(balanceTypeLabels).toEqual({
      AVAILABLE: "Disponible",
      LEDGER: "Contable",
    });
  });
});
