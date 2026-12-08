import { ViewTransition } from "react";
import { transferOutcome } from "@/lib/transfers/demo-transfers";
import "../movements/movements-layout.css";
import "./transfers-layout.css";
import { TransfersView } from "./_components/transfers-view";

export const metadata = { title: "Transferencias · Interwallets" };

export default async function TransfersPage({
  searchParams,
}: PageProps<"/transfers">) {
  const params = await searchParams;
  const scenario =
    params.scenario === "empty" || params.scenario === "single"
      ? params.scenario
      : "complete";
  const initialTab = params.tab === "history" ? "history" : "new";
  const outcome = transferOutcome(params.result) ?? "completed";
  const verification = transferOutcome(params.verification) ?? "completed";
  return (
    <ViewTransition enter="PageTransition">
      <TransfersView
        key={JSON.stringify([scenario, initialTab, outcome, verification])}
        scenario={scenario}
        initialTab={initialTab}
        outcome={outcome}
        verification={verification}
      />
    </ViewTransition>
  );
}
