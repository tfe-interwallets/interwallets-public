import { ViewTransition } from "react";
import { PageHeading } from "../_components/page-heading";

export const metadata = { title: "Movimientos · Interwallets" };

export default function MovementsPage() {
  return (
    <ViewTransition enter="PageTransition">
      <PageHeading>Movimientos</PageHeading>
    </ViewTransition>
  );
}
