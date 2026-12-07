import {
  demoBalancesEndpoint,
  type BalanceQuery,
  type BalanceSnapshot,
} from "./demo-balances";

export async function getBalances(query: BalanceQuery, signal: AbortSignal) {
  const { startDemoWorker } = await import("#demo-worker");
  await startDemoWorker();

  const response = await fetch(`${demoBalancesEndpoint}?query=${query}`, {
    cache: "no-store",
    redirect: "error",
    signal,
  });

  if (!response.ok) {
    throw new Error("Balance query failed.");
  }

  return (await response.json()) as BalanceSnapshot;
}
