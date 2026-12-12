/**
 * Integración 3: amounts carry their currency (RF-09, RF-11). Cents of currencies with two decimals.
 * `formatBalance` (lib/balances/demo-balances.ts) stays for Transferencias, which is still ARS-only demo data.
 */
const formats = new Map<string, Intl.NumberFormat>();

function currencyFormat(currency: string) {
  let format = formats.get(currency);
  if (!format) {
    format = new Intl.NumberFormat("es-AR", {
      style: "currency",
      currency,
      currencyDisplay: "symbol", // ARS "$", USD "US$" (narrowSymbol would show "$" for both)
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    });
    formats.set(currency, format);
  }
  return format;
}

export function formatMoney(cents: number, currency = "ARS") {
  try {
    return currencyFormat(currency).format(cents / 100);
  } catch {
    // Unknown ISO code: show the amount with the code instead of failing.
    return `${currency} ${(cents / 100).toFixed(2)}`;
  }
}

const currencyNames: Record<string, string> = {
  ARS: "Pesos argentinos",
  USD: "Dólares estadounidenses",
  EUR: "Euros",
};

export function currencyName(currency: string) {
  return currencyNames[currency] ?? currency;
}

export type BalanceType = "AVAILABLE" | "LEDGER";

export const balanceTypeLabels: Record<BalanceType, string> = {
  AVAILABLE: "Disponible",
  LEDGER: "Contable",
};
