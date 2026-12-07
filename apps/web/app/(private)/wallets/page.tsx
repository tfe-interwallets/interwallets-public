import { ViewTransition } from "react";
import { PageHeading } from "../_components/page-heading";

export const metadata = { title: "Billeteras · Interwallets" };

export default function WalletsPage() {
  return (
    <ViewTransition enter="PageTransition">
      <PageHeading>Billeteras</PageHeading>
    </ViewTransition>
  );
}
