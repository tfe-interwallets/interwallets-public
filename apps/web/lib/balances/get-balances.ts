import { bffFetch } from "@/lib/bff";
import type { BalanceSnapshot } from "./demo-balances";
// [MOCK-DEMO-INACTIVO] Integración 1 — imports used only by the former MSW call below.
// import { demoBalancesEndpoint, type BalanceQuery } from "./demo-balances";

/**
 * Aggregated balance per wallet: GET /api/bff/balances → query-service (⚠️ mock in memory, happy path).
 *
 * [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
 * `query=initial|refresh` → simulaba: la primera consulta venía SIN Ceibo (`Ceibo: null`, saldo parcial)
 * y la siguiente ("refresh") la completaba. UI afectada: BalanceNotice ("Ceibo no respondió" /
 * "Ceibo respondió · Se incorporaron $X al total") y `ceiboRecovered` en balances-view.tsx.
 * Reactivar en la iteración de pruebas de escenarios.
 */
export async function getBalances(signal: AbortSignal) {
  return bffFetch<BalanceSnapshot>("balances", { signal });
}

// [MOCK-DEMO-INACTIVO] Integración 1 — former call to the MSW worker in the browser (/api/demo/balances).
// export async function getBalances(query: BalanceQuery, signal: AbortSignal) {
//   const { startDemoWorker } = await import("#demo-worker");
//   await startDemoWorker();
//
//   const response = await fetch(`${demoBalancesEndpoint}?query=${query}`, {
//     cache: "no-store",
//     redirect: "error",
//     signal,
//   });
//
//   if (!response.ok) {
//     throw new Error("Balance query failed.");
//   }
//
//   return (await response.json()) as BalanceSnapshot;
// }
