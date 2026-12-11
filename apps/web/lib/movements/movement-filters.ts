import { addDays, format, parseISO } from "date-fns";
import { es } from "date-fns/locale";
import {
  // [MOCK-DEMO-INACTIVO] Integración 1 — "hoy" era la fecha fija 2026-12-01; ahora es la fecha real.
  // demoMovementsDay,
  movementAccount,
  movementStatuses,
  movementWallets,
  type Movement,
  type MovementAccountId,
  type MovementHistory,
  type MovementStatus,
  type MovementWalletId,
} from "./demo-movements";

type DateRange = { from: string; to: string };
export type MovementDateFilter =
  { kind: "week" | "month" } | ({ kind: "custom" } & DateRange);

export type MovementFilters = {
  date: MovementDateFilter | null;
  accounts: MovementAccountId[];
  wallets: MovementWalletId[];
  statuses: MovementStatus[];
};

export const emptyMovementFilters: MovementFilters = {
  date: null,
  accounts: [],
  wallets: [],
  statuses: [],
};

export function getMovementScope(
  provider: string | undefined,
  account: string | undefined,
): MovementFilters {
  const wallets = movementWallets.filter(
    (wallet) => !provider || wallet.id === provider,
  );
  if (account) {
    const match = wallets
      .flatMap((wallet) => [...wallet.accounts])
      .find(
        (candidate) =>
          candidate.id === account || candidate.lastFour === account,
      );
    if (match) return { ...emptyMovementFilters, accounts: [match.id] };
  }
  const wallet = wallets.find((candidate) => candidate.id === provider);
  return wallet
    ? {
        ...emptyMovementFilters,
        wallets: [wallet.id],
        accounts: wallet.accounts.map(({ id }) => id),
      }
    : emptyMovementFilters;
}

/**
 * Today's date (`yyyy-MM-dd`, local time). Integración 1: replaces the fixed `demoMovementsDay`;
 * the backend mock seeds its data relative to the current day, so the 7/30-day filters keep showing data.
 */
export function today() {
  return format(new Date(), "yyyy-MM-dd");
}

export function getMovementDateRange(date: MovementDateFilter): DateRange {
  if (date.kind === "custom") return date;
  // [MOCK-DEMO-INACTIVO] Integración 1 — antes el rango se calculaba desde `demoMovementsDay`:
  // from: format(addDays(parseISO(demoMovementsDay), date.kind === "week" ? -6 : -29), "yyyy-MM-dd"),
  // to: demoMovementsDay,
  const to = today();
  return {
    from: format(
      addDays(parseISO(to), date.kind === "week" ? -6 : -29),
      "yyyy-MM-dd",
    ),
    to,
  };
}

export function normalizeSearch(text: string) {
  return text
    .toLocaleLowerCase("es-AR")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .trim();
}

export function matchMovements(
  history: MovementHistory,
  filters: MovementFilters,
  query: string,
) {
  const term = normalizeSearch(query);
  const dates = filters.date && getMovementDateRange(filters.date);
  const available = filters.accounts.length
    ? [...history.movements, ...(history.scopedMovements ?? [])]
    : history.movements;
  return available
    .filter((movement) => {
      if (
        filters.accounts.length &&
        !filters.accounts.includes(movement.account)
      )
        return false;
      if (
        filters.statuses.length &&
        !filters.statuses.includes(movement.status)
      )
        return false;
      const day = movement.occurredAt.slice(0, 10);
      if (dates && (day < dates.from || day > dates.to)) return false;
      return (
        normalizeSearch(movement.title).includes(term) ||
        normalizeSearch(movement.id).includes(term)
      );
    })
    .sort(compareMovements);
}

function compareMovements(first: Movement, second: Movement) {
  return (
    Date.parse(second.occurredAt) - Date.parse(first.occurredAt) ||
    first.account.localeCompare(second.account) ||
    first.id.localeCompare(second.id)
  );
}

export function movementCoverage(
  history: MovementHistory,
  filters: MovementFilters,
) {
  const selected = movementWallets.filter(
    (wallet) =>
      !filters.accounts.length ||
      wallet.accounts.some(({ id }) => filters.accounts.includes(id)),
  );
  const missing = selected.filter(({ id }) =>
    history.unavailableWallets?.includes(id),
  );
  const available = selected.filter(
    ({ id }) => !history.unavailableWallets?.includes(id),
  );
  return {
    missing: missing.map(({ name }) => name),
    available: available.map(({ name }) => name),
  };
}

export function formatMovementRange(
  { from, to }: DateRange,
  includeYear = false,
) {
  const differentYears = from.slice(0, 4) !== to.slice(0, 4);
  const start = format(
    parseISO(from),
    differentYears ? "d MMM yyyy" : "d MMM",
    { locale: es },
  );
  const end = format(
    parseISO(to),
    includeYear || differentYears ? "d MMM yyyy" : "d MMM",
    { locale: es },
  );
  return `${start} – ${end}`;
}

export function getMovementFilterChips(filters: MovementFilters) {
  const chips: {
    kind: "date" | "wallet" | "status";
    label: string;
    remove: MovementFilters;
  }[] = [];
  if (filters.date) {
    const label =
      filters.date.kind === "custom"
        ? formatMovementRange(filters.date)
        : filters.date.kind === "week"
          ? "Últimos 7 días"
          : "Últimos 30 días";
    chips.push({ kind: "date", label, remove: { ...filters, date: null } });
  }
  for (const wallet of movementWallets) {
    const accounts = wallet.accounts.filter(({ id }) =>
      filters.accounts.includes(id),
    );
    if (
      filters.wallets.includes(wallet.id) ||
      (wallet.accounts.length > 1 && accounts.length === wallet.accounts.length)
    ) {
      chips.push({
        kind: "wallet",
        label: wallet.name,
        remove: {
          ...filters,
          wallets: filters.wallets.filter((id) => id !== wallet.id),
          accounts: filters.accounts.filter(
            (id) => movementAccount(id)?.wallet.id !== wallet.id,
          ),
        },
      });
      continue;
    }
    for (const account of accounts) {
      chips.push({
        kind: "wallet",
        label: `${wallet.name} · ${account.name} ···· ${account.lastFour}`,
        remove: {
          ...filters,
          accounts: filters.accounts.filter((id) => id !== account.id),
        },
      });
    }
  }
  for (const status of filters.statuses) {
    chips.push({
      kind: "status",
      label: movementStatuses[status],
      remove: {
        ...filters,
        statuses: filters.statuses.filter((item) => item !== status),
      },
    });
  }
  return chips;
}
