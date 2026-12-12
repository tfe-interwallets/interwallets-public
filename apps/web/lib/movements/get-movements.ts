import { bffFetch } from "@/lib/bff";
import {
  toMovementView,
  type MovementView,
  type QueryMovementHistory,
} from "./query-movements";
// [MOCK-DEMO-INACTIVO] Integración 1 — imports used only by the former MSW call below.
// import { demoMovementsEndpoint, type MovementScenario } from "./demo-movements";

/**
 * Unified movement history: GET /api/bff/movements → query-service, contract v2 (Integración 3). The response
 * carries the accounts, so the screen builds its catalog from it instead of the fixed Sauce/Junco/Ceibo one.
 * Partial results come from the real providers (`unavailableProviders`), reproducible with /sim-admin.
 *
 * [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
 * `?scenario=partial|error|empty` → simulaba: Junco sin respuesta | todas las billeteras caídas |
 * historial vacío. `?retry=1` → el reintento siempre "recuperaba" (sin billeteras caídas).
 * UI afectada: MovementsNotice (historial parcial / interrumpido + Reintentar), estado vacío y el
 * sufijo "disponibles" del resumen. Reactivar en la iteración de pruebas de escenarios.
 */
export async function getMovements(signal: AbortSignal): Promise<MovementView> {
  return toMovementView(
    await bffFetch<QueryMovementHistory>("movements", { signal }),
  );
}

// [MOCK-DEMO-INACTIVO] Integración 1 — former call to the MSW worker in the browser (/api/demo/movements).
// export async function getMovements(
//   signal: AbortSignal,
//   scenario: MovementScenario,
//   retry: boolean,
// ): Promise<MovementHistory> {
//   const { startDemoWorker } = await import("#demo-worker");
//   await startDemoWorker();
//   signal.throwIfAborted();
//
//   const url = new URL(demoMovementsEndpoint, window.location.origin);
//   if (scenario !== "complete") url.searchParams.set("scenario", scenario);
//   if (retry) url.searchParams.set("retry", "1");
//
//   const response = await fetch(url, {
//     cache: "no-store",
//     redirect: "error",
//     signal,
//   });
//
//   if (!response.ok) {
//     throw new Error("Movement history query failed.");
//   }
//
//   return (await response.json()) as MovementHistory;
// }
