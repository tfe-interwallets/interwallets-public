import { defaultScope, type LinkScope } from "@/lib/access/step-up";
import { bffFetch } from "@/lib/bff";
import type { BalanceSnapshot } from "@/lib/balances/types";
import type { ProvidersResponse, WalletOperation, WalletView } from "./types";

/*
 * Integración 3 — Billeteras reads the real consent-service (/api/bff/providers → /api/consent/providers) and joins
 * the balances of query-service (/api/bff/balances) by `accountId`. If query does not answer, the links still show.
 */
export async function getWallets(signal: AbortSignal): Promise<WalletView> {
  const [providers, balances] = await Promise.all([
    bffFetch<ProvidersResponse>("providers", { signal }),
    bffFetch<BalanceSnapshot>("balances", { signal }).catch(() => {
      signal.throwIfAborted();
      return null;
    }),
  ]);
  return { ...providers, balances };
}

const operationRequest = {
  link: { method: "POST", suffix: "link" },
  revoke: { method: "DELETE", suffix: "link" },
  renew: { method: "POST", suffix: "link/renew" },
} as const;

export async function linkProvider(
  id: string,
  scope: LinkScope,
  signal?: AbortSignal,
) {
  await bffFetch(`providers/${encodeURIComponent(id)}/link`, {
    method: "POST",
    ...(scope === defaultScope ? {} : { body: { scope } }),
    signal,
  });
}

/** Runs the operation and then reads the whole screen again (the accounts of the provider change). */
export async function changeWallet(
  provider: string,
  operation: WalletOperation,
  signal: AbortSignal,
  scope: LinkScope = defaultScope,
): Promise<WalletView> {
  if (operation === "link") {
    await linkProvider(provider, scope, signal);
    return getWallets(signal);
  }
  const { method, suffix } = operationRequest[operation];
  await bffFetch(`providers/${encodeURIComponent(provider)}/${suffix}`, {
    method,
    signal,
  });
  return getWallets(signal);
}

// [MOCK-DEMO-INACTIVO] Integración 1 — calls to /api/bff/wallets (mock in memory of consent-service), replaced by
// the real consent-service above:
// import { bffFetch } from "@/lib/bff";
// import type {
//   WalletOperation,
//   WalletProviderId,
//   WalletSnapshot,
// } from "./demo-wallets";
// // [MOCK-DEMO-INACTIVO] Integración 1 — imports used only by the former MSW call below.
// // import { demoWalletsEndpoint, type WalletScenario } from "./demo-wallets";
//
// /*
//  * Wallet links: /api/bff/wallets → consent-service (⚠️ mock in memory, NOT persistent, happy path).
//  *
//  * [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
//  * - `?scenario=empty` → sin billeteras vinculadas (estado vacío + "Vincular billetera").
//  * - `?scenario=partial` → Junco "Sin respuesta" con botón Reintentar en su tarjeta.
//  * - `?scenario=error` → 503 al listar ("No pudimos cargar tus billeteras" + Reintentar).
//  * - `refresh=1` (enviado en cada reintento) → el mock "recuperaba" partial/error.
//  * - `accounts=all` → sin el flag el mock mostraba solo la primera cuenta de cada proveedor (Junco con
//  *   el saldo de ahorros sumado a la principal); ahora siempre vienen todas las cuentas.
//  * - `fail=1` (página: `?fail=link|revoke|reactivate` o `?demo=link-error|revoke-error|reauthorize-error`)
//  *   → la operación fallaba una vez con 503 (toast de error y reintento).
//  * Reactivar en la iteración de pruebas de escenarios.
//  */
//
// export function getWallets(signal: AbortSignal) {
//   return bffFetch<WalletSnapshot>("wallets", { signal });
// }
//
// export function changeWallet(
//   provider: WalletProviderId,
//   operation: WalletOperation,
//   signal: AbortSignal,
// ) {
//   return bffFetch<WalletSnapshot>(
//     `wallets/${encodeURIComponent(provider)}/${operation}`,
//     { method: "POST", signal },
//   );
// }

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
