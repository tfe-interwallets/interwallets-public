import { auth } from "@/lib/access/auth";
import { IntegratedTransfers } from "./_components/integrated-transfers";
import { ViewTransition } from "react";
// [ESCENARIO-DESACTIVADO] Integración 1 — solo se usaba para leer ?result= y ?verification=.
// import { transferOutcome } from "@/lib/transfers/demo-transfers";
import "../movements/movements-layout.css";
import "./transfers-layout.css";
import { TransfersView } from "./_components/transfers-view";

export const metadata = { title: "Transferencias · Interwallets" };

export default async function TransfersPage({
  searchParams,
}: PageProps<"/transfers">) {
  if (process.env.TRANSFER_INTEGRATED === "true") {
    const session = await auth();
    if (!session?.user?.id) return null;
    return <IntegratedTransfers owner={session.user.id} />;
  }
  const params = await searchParams;
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz.
  // ?scenario=empty|single → simulaba: historial vacío | una sola cuenta sin destino posible.
  // ?result=completed|pending|rejected → resultado del envío elegido por el cliente.
  // ?verification=completed|pending|rejected → cómo se resolvía "Consultar estado" de una pendiente.
  // UI afectada: TransferHistory (vacío), TransferForm ("Sin cuentas disponibles"), toasts de resultado
  // y la nota "sigue pendiente". Reactivar en la iteración de pruebas de escenarios.
  // const scenario =
  //   params.scenario === "empty" || params.scenario === "single"
  //     ? params.scenario
  //     : "complete";
  // const outcome = transferOutcome(params.result) ?? "completed";
  // const verification = transferOutcome(params.verification) ?? "completed";
  const initialTab = params.tab === "history" ? "history" : "new";
  return (
    <ViewTransition enter="PageTransition">
      <TransfersView
        // [ESCENARIO-DESACTIVADO] antes: key={JSON.stringify([scenario, initialTab, outcome, verification])}
        key={initialTab}
        // scenario={scenario}
        initialTab={initialTab}
        // outcome={outcome}
        // verification={verification}
      />
    </ViewTransition>
  );
}
