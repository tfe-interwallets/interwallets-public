import { addDays, format, parseISO } from "date-fns";
import { es } from "date-fns/locale";
import { findAccount, type AccountCatalog } from "../providers/account-catalog";
import {
  // [MOCK-DEMO-INACTIVO] Integración 1 — "hoy" era la fecha fija 2026-12-01; ahora es la fecha real.
  // demoMovementsDay,
  movementStatuses,
  type Movement,
  type MovementHistory,
  type MovementStatus,
} from "./demo-movements";

type DateRange = { from: string; to: string };
export type MovementDateFilter =
  { kind: "week" | "month" } | ({ kind: "custom" } & DateRange);

/**
 * Integración 3: `accounts` and `wallets` are plain ids of the catalog in use (query-service accounts in
 * Movimientos, the legacy demo catalog in Transferencias). `wallets` only records "the whole wallet was selected".
 */
export type MovementFilters = {
  date: MovementDateFilter | null;
  accounts: string[];
  wallets: string[];
  statuses: MovementStatus[];
};

export const emptyMovementFilters: MovementFilters = {
  date: null,
  accounts: [],
  wallets: [],
  statuses: [],
};

/** Initial filters from `?provider=&account=` (account id or its last four characters). */
export function getMovementScope(
  catalog: AccountCatalog,
  provider: string | undefined,
  account: string | undefined,
): MovementFilters {
  const wallets = catalog.filter(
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

const argentinaDayFormat = new Intl.DateTimeFormat("en-CA", {
  timeZone: "America/Argentina/Buenos_Aires",
});

/**
 * Calendar day (`yyyy-MM-dd`) of an instant in Buenos Aires. Integración 3: query-service sends instants in UTC
 * (`…Z`), so the day can no longer be read from the string: 2026-12-02T01:00:00Z is still 1 Dec in Argentina.
 */
export function argentinaDay(instant: string | Date) {
  return argentinaDayFormat.format(
    typeof instant === "string" ? new Date(instant) : instant,
  );
}

/**
 * Today's date (`yyyy-MM-dd`) in Buenos Aires. Integración 1: replaces the fixed `demoMovementsDay`;
 * the backend mock seeds its data relative to the current day, so the 7/30-day filters keep showing data.
 * Integración 3: Buenos Aires instead of the browser's time zone, the same day as `argentinaDay`.
 */
export function today(now = new Date()) {
  // [MOCK-DEMO-INACTIVO] Integración 1 — antes: format(new Date(), "yyyy-MM-dd") (zona horaria del navegador).
  return argentinaDay(now);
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
      // [MOCK-DEMO-INACTIVO] Integración 1 — antes: movement.occurredAt.slice(0, 10). Servía con los datos
      // demo (offset -03:00) pero toma el día UTC con los instantes `…Z` de query-service.
      const day = argentinaDay(movement.occurredAt);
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
  catalog: AccountCatalog,
) {
  const selected = catalog.filter(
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

export function getMovementFilterChips(
  filters: MovementFilters,
  catalog: AccountCatalog,
) {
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
  for (const wallet of catalog) {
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
            (id) => findAccount(catalog, id)?.wallet.id !== wallet.id,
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
