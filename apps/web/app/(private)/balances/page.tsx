import { ViewTransition } from "react";
import { BalancesView } from "./_components/balances-view";

export const metadata = { title: "Saldos · Interwallets" };

export default function BalancesPage() {
  return (
    <ViewTransition enter="PageTransition">
      <BalancesView />
    </ViewTransition>
  );
}
