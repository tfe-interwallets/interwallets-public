import {
  movementWallets,
  type MovementAccountId,
  type MovementWalletId,
} from "@/lib/movements/demo-movements";

export const demoWalletsEndpoint = "/api/demo/wallets";
export const walletProviders = movementWallets;
export type WalletProvider = (typeof walletProviders)[number];
export type WalletProviderId = MovementWalletId;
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
};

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
