import type { BalanceType } from "../money";

/**
 * GET /api/queries/balances — contract v2 (Integración 3). Every amount keeps its provider, currency, balance type
 * and update instant (RF-09, RNF-11). An unknown amount is `null`, never zero (RF-18).
 */
export type AccountBalance = {
  accountId: string;
  maskedRef: string;
  currency: string;
  balanceType: BalanceType | null;
  cents: number | null;
  updatedAt: string | null;
  /** The provider's update instant is older than the threshold of query-service (RF-16). */
  stale: boolean;
};

export type ProviderBalances = {
  providerId: string;
  name: string;
  status: "ok" | "unavailable";
  reason?: "incomplete_response" | "circuit_open";
  accounts: AccountBalance[];
};

/** Current amounts by currency and type. Missing or stale contributions make a total partial. */
export type BalanceTotal = {
  currency: string;
  balanceType: BalanceType;
  cents: number;
  complete: boolean;
};

export type BalanceSnapshot = {
  consultedAt: string;
  providers: ProviderBalances[];
  totals: BalanceTotal[];
};

export function summarizeBalances(snapshot: BalanceSnapshot | null) {
  const providers = snapshot?.providers ?? [];
  const unavailable = providers.filter(({ status }) => status !== "ok");
  const hasStale = providers.some(({ accounts }) =>
    accounts.some(({ stale }) => stale),
  );
  const totals = snapshot?.totals ?? [];
  return {
    included: providers.filter(
      ({ status, accounts }) =>
        status === "ok" &&
        accounts.some(({ stale, cents }) => !stale && cents !== null),
    ).length,
    hasStale,
    expected: providers.length,
    unavailable,
    totals,
    complete:
      !hasStale &&
      unavailable.length === 0 &&
      totals.every(({ complete }) => complete),
  };
}

/** Providers that did not answer in `previous` and answered in `next`. */
export function recoveredProviders(
  previous: BalanceSnapshot | null,
  next: BalanceSnapshot,
) {
  if (!previous) return [];
  const missing = new Set(
    previous.providers
      .filter(({ status }) => status !== "ok")
      .map(({ providerId }) => providerId),
  );
  return next.providers.filter(
    ({ providerId, status }) => status === "ok" && missing.has(providerId),
  );
}

const argentina = "America/Argentina/Buenos_Aires";
const time = new Intl.DateTimeFormat("es-AR", {
  timeZone: argentina,
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});
const day = new Intl.DateTimeFormat("es-AR", {
  timeZone: argentina,
  day: "numeric",
  month: "short",
  year: "numeric",
});
const dayKey = new Intl.DateTimeFormat("en-CA", { timeZone: argentina });

/** «1 feb 2026»: built from parts, because es-AR formats it as «1 de feb de 2026». */
function shortDay(date: Date) {
  const parts = Object.fromEntries(
    day.formatToParts(date).map(({ type, value }) => [type, value]),
  );
  return `${parts.day} ${parts.month.replace(".", "")} ${parts.year}`;
}

/** «Hoy, 10:46» for today; «1 feb 2026, 07:15» otherwise (the real update instant, not a fixed «Hoy»). */
export function formatInstant(iso: string, now = new Date()) {
  const date = new Date(iso);
  const sameDay = dayKey.format(date) === dayKey.format(now);
  return `${sameDay ? "Hoy" : shortDay(date)}, ${time.format(date)}`;
}
