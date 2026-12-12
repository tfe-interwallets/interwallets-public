import { ViewTransition } from "react";
import "./movements-layout.css";
import { MovementsView } from "./_components/movements-view";

export const metadata = { title: "Movimientos · Interwallets" };

export default async function MovementsPage({
  searchParams,
}: PageProps<"/movements">) {
  const params = await searchParams;
  const provider =
    typeof params.provider === "string" ? params.provider : undefined;
  const account =
    typeof params.account === "string" ? params.account : undefined;
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
  // ?scenario=partial|error|empty → simulaba: Junco sin respuesta | todas caídas | historial vacío.
  // UI afectada: MovementsNotice (parcial/interrumpido) y estado vacío.
  // Reactivar en la iteración de pruebas de escenarios.
  // const scenario =
  //   params.scenario === "partial" ||
  //   params.scenario === "error" ||
  //   params.scenario === "empty"
  //     ? params.scenario
  //     : "complete";
  return (
    <ViewTransition enter="PageTransition">
      <MovementsView
        // [ESCENARIO-DESACTIVADO] antes: key={JSON.stringify([provider, account, scenario])}
        key={JSON.stringify([provider, account])}
        // Integración 3: el alcance se resuelve en el cliente con las cuentas que devuelve query-service.
        // Antes: initialFilters={getMovementScope(provider, account)} con el catálogo fijo.
        scope={{ provider, account }}
        // [ESCENARIO-DESACTIVADO] scenario={scenario}
      />
    </ViewTransition>
  );
}
