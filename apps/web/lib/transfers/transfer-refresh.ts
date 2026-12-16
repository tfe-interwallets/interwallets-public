import { bffFetch } from "@/lib/bff";
import type { BalanceSnapshot } from "@/lib/balances/types";
import type { QueryMovementHistory } from "@/lib/movements/query-movements";
import type { TransferResult } from "./types";

export async function refreshTransferData(
  result: TransferResult,
  signal: AbortSignal,
) {
  signal.throwIfAborted();
  const [balances, movements] = await Promise.all([
    bffFetch<BalanceSnapshot>("balances", { signal }).catch(() => null),
    bffFetch<QueryMovementHistory>("movements", { signal }).catch(() => null),
  ]);
  signal.throwIfAborted();
  const partial =
    !balances ||
    !movements ||
    balances.providers.some((p) => p.status !== "ok") ||
    movements.unavailableProviders.length > 0;
  return { result, balances, movements, partial };
}

export type RefreshResult = Awaited<ReturnType<typeof refreshTransferData>>;
