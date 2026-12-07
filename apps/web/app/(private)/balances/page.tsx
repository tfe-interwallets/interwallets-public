import { ViewTransition } from "react";
import { PageHeading } from "../_components/page-heading";

export const metadata = { title: "Saldos · Interwallets" };

export default function BalancesPage() {
  return (
    <ViewTransition enter="PageTransition">
      <PageHeading>Saldos</PageHeading>
    </ViewTransition>
  );
}
