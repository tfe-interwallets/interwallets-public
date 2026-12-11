// [MOCK-DEMO-INACTIVO] Integración 1 — MSW endpoint and fixed demo day. The UI now calls
// /api/bff/movements and uses the real date (`today()` in movement-filters.ts). Kept for the MSW handlers.
export const demoMovementsEndpoint = "/api/demo/movements";
export const demoMovementsDay = "2026-12-01";

export const movementWallets = [
  {
    id: "sauce",
    name: "Sauce (Hard Front)",
    accounts: [
      {
        id: "sauce-main",
        name: "Cuenta principal (Hard Front)",
        lastFour: "1358",
      },
    ],
  },
  {
    id: "junco",
    name: "Junco (Hard Front)",
    accounts: [
      {
        id: "junco-main",
        name: "Cuenta principal (Hard Front)",
        lastFour: "4821",
      },
      { id: "junco-savings", name: "Ahorros (Hard Front)", lastFour: "9076" },
    ],
  },
  {
    id: "ceibo",
    name: "Ceibo (Hard Front)",
    accounts: [
      {
        id: "ceibo-main",
        name: "Cuenta principal (Hard Front)",
        lastFour: "6734",
      },
    ],
  },
] as const;

export type MovementWallet = (typeof movementWallets)[number];
export type MovementWalletId = MovementWallet["id"];
export type MovementAccountId = MovementWallet["accounts"][number]["id"];
export type MovementStatus = "completed" | "rejected" | "pending";
// [ESCENARIO-DESACTIVADO] Integración 1 — kept for the MSW handler and the future scenario tests.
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

export const exampleMovements: Movement[] = [
  {
    id: "IW-261201-0044",
    title: "Transferencia recibida (Hard Front)",
    kind: "received",
    account: "sauce-main",
    occurredAt: "2026-12-01T18:42:00-03:00",
    status: "completed",
    cents: 2_850_000,
  },
  {
    id: "IW-261201-0043",
    title: "Pago de internet (Hard Front)",
    kind: "service",
    account: "junco-main",
    occurredAt: "2026-12-01T16:20:00-03:00",
    status: "completed",
    cents: -1_485_000,
  },
  {
    id: "IW-261201-0042",
    title: "Envío a Junco (Hard Front)",
    kind: "transfer",
    account: "sauce-main",
    destination: "junco-main",
    occurredAt: "2026-12-01T12:08:00-03:00",
    status: "pending",
    cents: -1_250_000,
  },
  {
    id: "IW-261130-0041",
    title: "Envío a Sauce (Hard Front)",
    kind: "transfer",
    account: "ceibo-main",
    destination: "sauce-main",
    occurredAt: "2026-11-30T20:14:00-03:00",
    status: "rejected",
    cents: -800_000,
  },
  {
    id: "IW-261130-0040",
    title: "Ingreso a billetera (Hard Front)",
    kind: "credit",
    account: "ceibo-main",
    occurredAt: "2026-11-30T10:35:00-03:00",
    status: "completed",
    cents: 3_420_000,
  },
];
