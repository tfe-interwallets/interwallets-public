import type { AccountBalance, BalanceSnapshot } from "../balances/types";

/**
 * GET /api/consent/providers — consent-service (Integración 3). Lists every provider of the catalog with the
 * user's link status. Links and consents only: balances come from query-service and are joined by `accountId`.
 */
export type ProviderStatus = "not_linked" | "linked" | "expired" | "revoked";

export type ConsentAccount = {
  /** Id of the linked account in consent-service (never the provider's account number, RNF-41). */
  id: string;
  currency: string;
  maskedRef: string;
};

export type ConsentProvider = {
  id: string;
  name: string;
  status: ProviderStatus;
  supportsTransfers?: boolean;
  scope: "READ" | "TRANSFER" | null;
  /** Expiry of the current consent; `null` when never linked or revoked. */
  expiresAt: string | null;
  accounts: ConsentAccount[];
};

export type ProvidersResponse = {
  providers: ConsentProvider[];
  unavailable: string[];
};

/** link → POST providers/:id/link · revoke → DELETE providers/:id/link · renew → POST providers/:id/link/renew. */
export type WalletOperation = "link" | "revoke" | "renew";

/**
 * What the Billeteras screen renders: consent's providers plus query's balances. `balances` is `null` when
 * query-service did not answer; the links still show, with unknown amounts.
 */
export type WalletView = ProvidersResponse & {
  balances: BalanceSnapshot | null;
};

/** Providers the user linked at some point (the cards); `not_linked` ones only appear in the chooser. */
export function visibleProviders(view: WalletView | null) {
  return (view?.providers ?? []).filter(
    ({ status }) => status !== "not_linked",
  );
}

/** The balance of one linked account, or `undefined` when query-service does not list it. */
export function accountBalance(
  view: WalletView | null,
  accountId: string,
): AccountBalance | undefined {
  for (const provider of view?.balances?.providers ?? [])
    for (const account of provider.accounts)
      if (account.accountId === accountId) return account;
  return undefined;
}

/** The provider did not answer consent or query (RF-18): its amounts are unknown, never zero. */
export function providerUnavailable(view: WalletView | null, id: string) {
  if (!view) return false;
  if (view.unavailable.includes(id)) return true;
  return (
    view.balances?.providers.some(
      ({ providerId, status }) => providerId === id && status !== "ok",
    ) ?? false
  );
}

/** Operation offered from the chooser for a provider in this status. */
export function operationFor(status: ProviderStatus): WalletOperation {
  return status === "expired" ? "renew" : "link";
}
