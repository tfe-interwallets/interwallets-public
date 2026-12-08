import { ViewTransition } from "react";
import type { WalletOperation } from "@/lib/wallets/demo-wallets";
import { WalletsView } from "./_components/wallets-view";

export const metadata = { title: "Billeteras · Interwallets" };

const legacyFailures = new Map<string, WalletOperation>([
  ["link-error", "link"],
  ["revoke-error", "revoke"],
  ["reauthorize-error", "reactivate"],
]);

export default async function WalletsPage({
  searchParams,
}: PageProps<"/wallets">) {
  const { scenario: requested, accounts, fail, demo } = await searchParams;
  const scenarioParam = requested ?? (demo === "link-error" ? "empty" : demo);
  const scenario =
    scenarioParam === "empty" ||
    scenarioParam === "partial" ||
    scenarioParam === "error"
      ? scenarioParam
      : "complete";
  const failureParam =
    fail ?? (typeof demo === "string" ? legacyFailures.get(demo) : undefined);
  const failure =
    failureParam === "link" ||
    failureParam === "revoke" ||
    failureParam === "reactivate"
      ? failureParam
      : undefined;
  const expanded = accounts === "all";
  return (
    <ViewTransition enter="PageTransition">
      <WalletsView
        key={JSON.stringify([scenario, expanded, failure])}
        scenario={scenario}
        expanded={expanded}
        failure={failure}
      />
    </ViewTransition>
  );
}
