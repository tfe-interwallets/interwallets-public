// [MOCK-DEMO-INACTIVO] Integración 1 — MSW endpoint; the UI now calls /api/bff/balances.
export const demoBalancesEndpoint = "/api/demo/balances";

export const balanceWallets = ["Sauce", "Junco", "Ceibo"] as const;
export type BalanceWallet = (typeof balanceWallets)[number];
// [ESCENARIO-DESACTIVADO] Integración 1 — `initial` returned a partial snapshot (Ceibo null), `refresh`
// the complete one. Kept for the MSW handler and the future scenario tests.
export type BalanceQuery = "initial" | "refresh";

type WalletBalance = { cents: number; time: string } | null;

export type BalanceSnapshot = {
  time: string;
  wallets: Record<BalanceWallet, WalletBalance>;
};

export function summarizeBalances(snapshot: BalanceSnapshot | null) {
  const available = snapshot
    ? Object.values(snapshot.wallets).filter((balance) => balance !== null)
    : [];

  return {
    included: available.length,
    complete: available.length === balanceWallets.length,
    total: available.reduce((sum, balance) => sum + balance.cents, 0),
  };
}

const amountFormat = new Intl.NumberFormat("es-AR", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

export function formatBalance(cents: number) {
  return `$ ${amountFormat.format(cents / 100)}`;
}

export const exampleBalances: BalanceSnapshot = {
  time: "10:46",
  wallets: {
    Sauce: { cents: 5_840_000, time: "10:46" },
    Junco: { cents: 3_440_000, time: "10:46" },
    Ceibo: { cents: 3_260_000, time: "10:46" },
  },
};
