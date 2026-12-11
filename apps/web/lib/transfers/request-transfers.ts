import { bffFetch } from "@/lib/bff";
import type {
  TransferDraft,
  TransferResult,
  TransferSnapshot,
} from "./demo-transfers";
// [MOCK-DEMO-INACTIVO] Integración 1 — imports used only by the former MSW calls below.
// import {
//   demoTransfersEndpoint,
//   type OwnTransfer,
//   type TransferScenario,
// } from "./demo-transfers";

/*
 * Own transfers: /api/bff/transfers → transfer-service (⚠️ mock in memory, NOT persistent, happy path).
 *
 * [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
 * - `?scenario=empty` → historial vacío (TransferHistory muestra su estado vacío).
 * - `?scenario=single` → una sola cuenta con saldo, sin destino posible ("Sin cuentas disponibles").
 * - `outcome` en el body al enviar (página: `?result=completed|pending|rejected`) → el cliente elegía el
 *   resultado; ahora lo decide el backend (rejected solo si el monto supera el saldo).
 * - `outcome` en el body al consultar (página: `?verification=...`) → el cliente elegía cómo se resolvía
 *   una pendiente; ahora el backend la resuelve siempre como completed.
 * Reactivar en la iteración de pruebas de escenarios.
 */

export function getTransfers(signal: AbortSignal) {
  return bffFetch<TransferSnapshot>("transfers", { signal });
}

/** `token` is the idempotency key: retrying with the same token returns the same transfer. */
export function sendTransfer(
  draft: TransferDraft,
  token: string,
  signal: AbortSignal,
) {
  return bffFetch<TransferResult>("transfers", {
    method: "POST",
    body: draft,
    headers: { "Idempotency-Key": token },
    signal,
  });
}

export function checkTransfer(id: string, signal: AbortSignal) {
  return bffFetch<TransferResult>(`transfers/${encodeURIComponent(id)}/check`, {
    method: "POST",
    signal,
  });
}

// [MOCK-DEMO-INACTIVO] Integración 1 — former calls to the MSW worker in the browser (/api/demo/transfers).
// type TransferCommand =
//   | {
//       kind: "send";
//       token: string;
//       draft: TransferDraft;
//       outcome: OwnTransfer["status"];
//     }
//   | { kind: "check"; id: string; outcome: OwnTransfer["status"] };
//
// async function request<T>(
//   scenario: TransferScenario,
//   signal: AbortSignal,
//   command?: TransferCommand,
// ): Promise<T> {
//   const { startDemoWorker } = await import("#demo-worker");
//   await startDemoWorker();
//   signal.throwIfAborted();
//   const url = new URL(demoTransfersEndpoint, window.location.origin);
//   url.searchParams.set("scenario", scenario);
//   const response = await fetch(url, {
//     cache: "no-store",
//     redirect: "error",
//     method: command ? "POST" : "GET",
//     headers: command && { "Content-Type": "application/json" },
//     body: command && JSON.stringify(command),
//     signal,
//   });
//   if (!response.ok) throw new Error("Transfer request failed.");
//   return (await response.json()) as T;
// }
//
// export function getTransfers(scenario: TransferScenario, signal: AbortSignal) {
//   return request<TransferSnapshot>(scenario, signal);
// }
//
// export function changeTransfer(
//   scenario: TransferScenario,
//   signal: AbortSignal,
//   command: TransferCommand,
// ) {
//   return request<TransferResult>(scenario, signal, command);
// }
