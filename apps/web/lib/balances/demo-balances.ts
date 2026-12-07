export const demoBalancesEndpoint = "/api/demo/balances";

export const balanceWallets = ["Sauce", "Junco", "Ceibo"] as const;
export type BalanceWallet = (typeof balanceWallets)[number];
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
