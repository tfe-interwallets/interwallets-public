export const demoMovementsEndpoint = "/api/demo/movements";
export const demoMovementsDay = "2026-12-01";

export const movementWallets = [
  {
    id: "sauce",
    name: "Sauce",
    accounts: [
      { id: "sauce-main", name: "Cuenta principal", lastFour: "1358" },
    ],
  },
  {
    id: "junco",
    name: "Junco",
    accounts: [
      { id: "junco-main", name: "Cuenta principal", lastFour: "4821" },
      { id: "junco-savings", name: "Ahorros", lastFour: "9076" },
    ],
  },
  {
    id: "ceibo",
    name: "Ceibo",
    accounts: [
      { id: "ceibo-main", name: "Cuenta principal", lastFour: "6734" },
    ],
  },
] as const;

export type MovementWallet = (typeof movementWallets)[number];
export type MovementWalletId = MovementWallet["id"];
export type MovementAccountId = MovementWallet["accounts"][number]["id"];
export type MovementStatus = "completed" | "rejected" | "pending";
export type MovementScenario = "complete" | "partial" | "error" | "empty";

export const movementStatuses = {
  completed: "Completada",
  rejected: "Rechazada",
  pending: "Pendiente",
} satisfies Record<MovementStatus, string>;

export function movementAccount(id: MovementAccountId) {
  for (const wallet of movementWallets) {
    const account = wallet.accounts.find((account) => account.id === id);
    if (account) return { wallet, account };
  }
}

export type Movement = {
  id: string;
  title: string;
  kind: "received" | "credit" | "service" | "transfer";
  account: MovementAccountId;
  destination?: MovementAccountId;
  occurredAt: string;
  status: MovementStatus;
  cents: number;
};

export type MovementHistory = {
  consultedAt: string;
  movements: Movement[];
  scopedMovements?: Movement[];
  unavailableWallets?: MovementWalletId[];
};
