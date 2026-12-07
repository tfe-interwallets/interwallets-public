import { ViewTransition } from "react";
import { PageHeading } from "../_components/page-heading";

export const metadata = { title: "Transferencias · Interwallets" };

export default function TransfersPage() {
  return (
    <ViewTransition enter="PageTransition">
      <PageHeading>Transferencias</PageHeading>
    </ViewTransition>
  );
}
