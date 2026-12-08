import { ViewTransition } from "react";
import { getMovementScope } from "@/lib/movements/movement-filters";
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
  const scenario =
    params.scenario === "partial" ||
    params.scenario === "error" ||
    params.scenario === "empty"
      ? params.scenario
      : "complete";
  return (
    <ViewTransition enter="PageTransition">
      <MovementsView
        key={JSON.stringify([provider, account, scenario])}
        initialFilters={getMovementScope(provider, account)}
        scenario={scenario}
      />
    </ViewTransition>
  );
}
