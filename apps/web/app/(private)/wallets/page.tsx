import { ViewTransition } from "react";
// [ESCENARIO-DESACTIVADO] Integración 1 — solo lo usaba `legacyFailures`.
// import type { WalletOperation } from "@/lib/wallets/demo-wallets";
import { WalletsView } from "./_components/wallets-view";

export const metadata = { title: "Billeteras · Interwallets" };

/*
 * [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz. Parámetros de URL que forzaban escenarios
 * del mock MSW (reactivar en la iteración de pruebas de escenarios):
 *   ?scenario=empty|partial|error → sin billeteras | Junco "Sin respuesta" | error al listar (503).
 *   ?accounts=all                 → mostrar todas las cuentas (sin el flag: solo la primera por proveedor).
 *   ?fail=link|revoke|reactivate  → la operación indicada fallaba una vez (503).
 *   ?demo=link-error|revoke-error|reauthorize-error → alias legacy de ?fail= (link-error además
 *                                   arrancaba con scenario=empty).
 *
 * const legacyFailures = new Map<string, WalletOperation>([
 *   ["link-error", "link"],
 *   ["revoke-error", "revoke"],
 *   ["reauthorize-error", "reactivate"],
 * ]);
 *
 * export default async function WalletsPage({ searchParams }: PageProps<"/wallets">) {
 *   const { scenario: requested, accounts, fail, demo } = await searchParams;
 *   const scenarioParam = requested ?? (demo === "link-error" ? "empty" : demo);
 *   const scenario =
 *     scenarioParam === "empty" || scenarioParam === "partial" || scenarioParam === "error"
 *       ? scenarioParam
 *       : "complete";
 *   const failureParam =
 *     fail ?? (typeof demo === "string" ? legacyFailures.get(demo) : undefined);
 *   const failure =
 *     failureParam === "link" || failureParam === "revoke" || failureParam === "reactivate"
 *       ? failureParam
 *       : undefined;
 *   const expanded = accounts === "all";
 *   return (
 *     <ViewTransition enter="PageTransition">
 *       <WalletsView
 *         key={JSON.stringify([scenario, expanded, failure])}
 *         scenario={scenario}
 *         expanded={expanded}
 *         failure={failure}
 *       />
 *     </ViewTransition>
 *   );
 * }
 */
export default function WalletsPage() {
  return (
    <ViewTransition enter="PageTransition">
      <WalletsView />
    </ViewTransition>
  );
}
