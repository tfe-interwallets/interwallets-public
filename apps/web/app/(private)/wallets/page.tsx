import { ViewTransition } from "react";
import { WalletsView } from "./_components/wallets-view";

export const metadata = { title: "Billeteras · Interwallets" };

export default function WalletsPage() {
  return (
    <ViewTransition enter="PageTransition">
      <WalletsView />
    </ViewTransition>
  );
}
