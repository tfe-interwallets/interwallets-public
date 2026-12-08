export type ProviderId = "sauce" | "junco" | "ceibo";
export type ConnectionStatus = "connected" | "attention";

export type WalletAccount = {
  id: string;
  provider: ProviderId;
  providerName: string;
  accountName: string;
  accountNumber: string;
  updatedAt: string;
  balance: string;
  status: ConnectionStatus;
  capabilities: string[];
};

export type WalletsSnapshot = {
  accounts: WalletAccount[];
  partial: boolean;
};

export type WalletsScenario =
  | "default"
  | "empty"
  | "partial"
  | "error"
  | "link-error"
  | "revoke-error"
  | "reauthorize-error";

export type WalletOperation = "link" | "revoke" | "reauthorize";

export const providers: { id: ProviderId; name: string; initials: string }[] = [
  { id: "sauce", name: "Sauce", initials: "S" },
  { id: "junco", name: "Junco", initials: "J" },
  { id: "ceibo", name: "Ceibo", initials: "C" },
];
