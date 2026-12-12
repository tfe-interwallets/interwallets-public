/**
 * Providers and accounts a screen can show, filter and describe. Movimientos builds it from the accounts that
 * query-service returns; Transferencias passes the legacy demo catalog (`movementWallets`), which has the same shape.
 */
export type CatalogAccount = {
  id: string;
  name: string;
  lastFour: string;
  currency?: string;
};

export type CatalogWallet = {
  id: string;
  name: string;
  accounts: readonly CatalogAccount[];
};

export type AccountCatalog = readonly CatalogWallet[];

export function findAccount(catalog: AccountCatalog, id: string) {
  for (const wallet of catalog) {
    const account = wallet.accounts.find((candidate) => candidate.id === id);
    if (account) return { wallet, account };
  }
}

/** Account as query-service returns it (contract v2). */
export type AccountRef = {
  accountId: string;
  providerId: string;
  providerName: string;
  maskedRef: string;
  currency: string;
};

/** Last characters of a masked reference: `****0001` → `0001`. */
export function lastFour(maskedRef: string) {
  return maskedRef.replace(/^\*+/, "").slice(-4);
}

/** Groups the accounts by provider, keeping the order in which each provider first appears. */
export function catalogFromAccounts(
  accounts: readonly AccountRef[],
): AccountCatalog {
  const wallets = new Map<
    string,
    CatalogWallet & { accounts: CatalogAccount[] }
  >();
  for (const account of accounts) {
    const wallet = wallets.get(account.providerId) ?? {
      id: account.providerId,
      name: account.providerName,
      accounts: [],
    };
    wallet.accounts.push({
      id: account.accountId,
      name: `Cuenta en ${account.currency}`,
      lastFour: lastFour(account.maskedRef),
      currency: account.currency,
    });
    wallets.set(account.providerId, wallet);
  }
  return [...wallets.values()];
}
