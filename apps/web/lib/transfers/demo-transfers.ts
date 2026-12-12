import {
  demoMovementsDay,
  movementAccount,
  movementWallets,
  type Movement,
  type MovementAccountId,
} from "@/lib/movements/demo-movements";
import {
  argentinaDay,
  getMovementDateRange,
  normalizeSearch,
  type MovementFilters,
} from "@/lib/movements/movement-filters";

// [MOCK-DEMO-INACTIVO] Integración 1 — MSW endpoint; the UI now calls /api/bff/transfers.
export const demoTransfersEndpoint = "/api/demo/transfers";
export const transferAccounts = movementWallets.flatMap(({ accounts }) =>
  accounts.map(({ id }) => id),
);

// [ESCENARIO-DESACTIVADO] Integración 1 — kept for the MSW handler and the future scenario tests.
export type TransferScenario = "complete" | "empty" | "single";
export type OwnTransfer = Movement<MovementAccountId> & {
  kind: "transfer";
  destination: MovementAccountId;
  rejection?: "balance" | "provider";
};

export type TransferDraft = {
  account: MovementAccountId;
  destination: MovementAccountId;
  cents: number;
};

export type TransferSnapshot = {
  balances: Partial<Record<MovementAccountId, number>>;
  history: OwnTransfer[];
};

export type TransferResult = {
  snapshot: TransferSnapshot;
  transfer: OwnTransfer;
};

export function transferOutcome(value: unknown) {
  return value === "completed" || value === "rejected" || value === "pending"
    ? value
    : undefined;
}

export function ownTransfer(
  id: string,
  occurredAt: string,
  draft: TransferDraft,
  status: OwnTransfer["status"],
  rejection?: OwnTransfer["rejection"],
): OwnTransfer {
  return {
    ...draft,
    id,
    occurredAt,
    status,
    rejection,
    kind: "transfer",
    title: `Envío a ${movementAccount(draft.destination)?.wallet.name}`,
  };
}

export function matchTransfers(
  history: OwnTransfer[],
  filters: MovementFilters,
  query: string,
) {
  const term = normalizeSearch(query);
  const dates = filters.date && getMovementDateRange(filters.date);
  return history.filter((transfer) => {
    if (filters.statuses.length && !filters.statuses.includes(transfer.status))
      return false;
    // Integración 3: day in Buenos Aires, whatever the offset of the instant (same rule as Movimientos).
    const day = argentinaDay(transfer.occurredAt);
    if (dates && (day < dates.from || day > dates.to)) return false;
    const destination = movementAccount(transfer.destination);
    return [
      transfer.id,
      transfer.title,
      destination?.account.name ?? "",
      destination?.account.lastFour ?? "",
    ].some((value) => normalizeSearch(value).includes(term));
  });
}

export function parseTransferAmount(raw: string, available: number) {
  const value = raw.trim();
  if (!value) return { error: "required" } as const;
  const parts = /^(-?)(\d+)(?:[,.](\d+))?$/.exec(
    /^-?\d{1,3}(?:\.\d{3})+(?:,\d+)?$/.test(value)
      ? value.replaceAll(".", "")
      : value,
  );
  if (!parts) return { error: "format" } as const;
  const [, sign, integer, fraction = ""] = parts;
  if (fraction.length > 2) return { error: "precision" } as const;
  const cents = Number(integer) * 100 + Number(fraction.padEnd(2, "0"));
  if (sign || cents === 0) return { error: "positive" } as const;
  if (!Number.isSafeInteger(cents) || cents > available)
    return { error: "balance" } as const;
  return { cents } as const;
}

// [MOCK-DEMO-INACTIVO] Integración 1 — only the MSW handler uses this; transfer-service now generates
// the reference (IW-yyMMdd-NNNN) and the timestamp.
export function nextTransferRecord(count: number) {
  const date = new Date(`${demoMovementsDay}T12:10:00-03:00`);
  date.setUTCMinutes(date.getUTCMinutes() + count);
  return {
    reference: `IW-261201-${String(45 + count).padStart(4, "0")}`,
    occurredAt: date.toISOString(),
  };
}

function seed(
  id: string,
  when: string,
  account: TransferDraft["account"],
  destination: TransferDraft["destination"],
  cents: number,
  status: OwnTransfer["status"],
) {
  return ownTransfer(
    id,
    `${when}:00-03:00`,
    { account, destination, cents },
    status,
    status === "rejected" ? "provider" : undefined,
  );
}

export const exampleTransferHistory = [
  seed(
    "IW-261201-0042",
    "2026-12-01T12:08",
    "sauce-main",
    "junco-savings",
    1_250_000,
    "pending",
  ),
  seed(
    "IW-261130-0038",
    "2026-11-30T20:14",
    "ceibo-main",
    "sauce-main",
    800_000,
    "rejected",
  ),
  seed(
    "IW-261128-0036",
    "2026-11-28T10:26",
    "junco-main",
    "ceibo-main",
    540_000,
    "completed",
  ),
  seed(
    "IW-261127-0033",
    "2026-11-27T15:42",
    "ceibo-main",
    "sauce-main",
    625_000,
    "completed",
  ),
  seed(
    "IW-261125-0029",
    "2026-11-25T17:31",
    "sauce-main",
    "junco-main",
    310_000,
    "completed",
  ),
];
