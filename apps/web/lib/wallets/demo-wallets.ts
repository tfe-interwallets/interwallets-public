import {
  movementWallets,
  type MovementAccountId,
  type MovementWalletId,
} from "@/lib/movements/demo-movements";

// [MOCK-DEMO-INACTIVO] Integración 1 — endpoint of the MSW worker; the UI now calls /api/bff/wallets.
export const demoWalletsEndpoint = "/api/demo/wallets";
export const walletProviders = movementWallets;
export type WalletProvider = (typeof walletProviders)[number];
export type WalletProviderId = MovementWalletId;
// [ESCENARIO-DESACTIVADO] Integración 1 — kept for the MSW handler and the future scenario tests.
export type WalletScenario = "complete" | "empty" | "partial" | "error";
export type WalletOperation = "link" | "revoke" | "reactivate";

export type WalletConnection = {
  id: WalletProviderId;
  status: "linked" | "revoked";
  accounts: MovementAccountId[];
};

export type WalletSnapshot = {
  connections: WalletConnection[];
  unavailable: WalletProviderId[];
  /**
   * Integración 1 — contract extension: last sync time (`HH:mm`) sent by consent-service.
   * Replaces the hardcoded `demoSyncTime`.
   */
  syncedAt: string;
  /**
   * Integración 1 — contract extension: balance in cents per linked account sent by consent-service.
   * Replaces `walletBalances` / `walletAccountBalance`.
   */
  balances: Partial<Record<MovementAccountId, number>>;
};

// [MOCK-DEMO-INACTIVO] Integración 1 — demo fixtures below are no longer read by the wallet screen
// (it uses `snapshot.balances` / `snapshot.syncedAt`). Kept for the MSW handlers and the quick guide.
export const walletBalances = {
  "sauce-main": 5_840_000,
  "junco-main": 2_440_000,
  "junco-savings": 1_000_000,
  "ceibo-main": 3_260_000,
} satisfies Record<MovementAccountId, number>;

export function walletAccountBalance(
  accountId: MovementAccountId,
  connection: WalletConnection,
) {
  if (
    accountId === "junco-main" &&
    !connection.accounts.includes("junco-savings")
  ) {
    return walletBalances["junco-main"] + walletBalances["junco-savings"];
  }
  return walletBalances[accountId];
}

export const demoSyncTime = "10:46";
