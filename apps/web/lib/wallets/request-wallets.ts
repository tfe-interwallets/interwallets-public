import { bffFetch } from "@/lib/bff";
import type {
  WalletOperation,
  WalletProviderId,
  WalletSnapshot,
} from "./demo-wallets";
// [MOCK-DEMO-INACTIVO] Integración 1 — imports used only by the former MSW call below.
// import { demoWalletsEndpoint, type WalletScenario } from "./demo-wallets";

/*
 * Wallet links: /api/bff/wallets → consent-service (⚠️ mock in memory, NOT persistent, happy path).
 *
 * [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
 * - `?scenario=empty` → sin billeteras vinculadas (estado vacío + "Vincular billetera").
 * - `?scenario=partial` → Junco "Sin respuesta" con botón Reintentar en su tarjeta.
 * - `?scenario=error` → 503 al listar ("No pudimos cargar tus billeteras" + Reintentar).
 * - `refresh=1` (enviado en cada reintento) → el mock "recuperaba" partial/error.
 * - `accounts=all` → sin el flag el mock mostraba solo la primera cuenta de cada proveedor (Junco con
 *   el saldo de ahorros sumado a la principal); ahora siempre vienen todas las cuentas.
 * - `fail=1` (página: `?fail=link|revoke|reactivate` o `?demo=link-error|revoke-error|reauthorize-error`)
 *   → la operación fallaba una vez con 503 (toast de error y reintento).
 * Reactivar en la iteración de pruebas de escenarios.
 */

export function getWallets(signal: AbortSignal) {
  return bffFetch<WalletSnapshot>("wallets", { signal });
}

export function changeWallet(
  provider: WalletProviderId,
  operation: WalletOperation,
  signal: AbortSignal,
) {
  return bffFetch<WalletSnapshot>(
    `wallets/${encodeURIComponent(provider)}/${operation}`,
    { method: "POST", signal },
  );
}

// [MOCK-DEMO-INACTIVO] Integración 1 — former call to the MSW worker in the browser (/api/demo/wallets).
// export async function requestWallets({
//   scenario,
//   expanded,
//   refreshed,
//   signal,
//   mutation,
// }: {
//   scenario: WalletScenario;
//   expanded: boolean;
//   refreshed: boolean;
//   signal: AbortSignal;
//   mutation?: {
//     operation: WalletOperation;
//     provider: WalletProviderId;
//     fail: boolean;
//   };
// }): Promise<WalletSnapshot> {
//   const { startDemoWorker } = await import("#demo-worker");
//   await startDemoWorker();
//   signal.throwIfAborted();
//   const url = new URL(demoWalletsEndpoint, window.location.origin);
//   url.searchParams.set("scenario", scenario);
//   if (expanded) url.searchParams.set("accounts", "all");
//   if (refreshed) url.searchParams.set("refresh", "1");
//   if (mutation) {
//     url.searchParams.set("operation", mutation.operation);
//     url.searchParams.set("provider", mutation.provider);
//     if (mutation.fail) url.searchParams.set("fail", "1");
//   }
//   const response = await fetch(url, {
//     cache: "no-store",
//     redirect: "error",
//     method: mutation ? "POST" : "GET",
//     signal,
//   });
//   if (!response.ok) throw new Error("Wallet request failed.");
//   return (await response.json()) as WalletSnapshot;
// }
