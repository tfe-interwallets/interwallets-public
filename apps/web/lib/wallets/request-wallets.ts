import {
  demoWalletsEndpoint,
  type WalletOperation,
  type WalletProviderId,
  type WalletScenario,
  type WalletSnapshot,
} from "./demo-wallets";

export async function requestWallets({
  scenario,
  expanded,
  refreshed,
  signal,
  mutation,
}: {
  scenario: WalletScenario;
  expanded: boolean;
  refreshed: boolean;
  signal: AbortSignal;
  mutation?: {
    operation: WalletOperation;
    provider: WalletProviderId;
    fail: boolean;
  };
}): Promise<WalletSnapshot> {
  const { startDemoWorker } = await import("#demo-worker");
  await startDemoWorker();
  signal.throwIfAborted();
  const url = new URL(demoWalletsEndpoint, window.location.origin);
  url.searchParams.set("scenario", scenario);
  if (expanded) url.searchParams.set("accounts", "all");
  if (refreshed) url.searchParams.set("refresh", "1");
  if (mutation) {
    url.searchParams.set("operation", mutation.operation);
    url.searchParams.set("provider", mutation.provider);
    if (mutation.fail) url.searchParams.set("fail", "1");
  }
  const response = await fetch(url, {
    cache: "no-store",
    redirect: "error",
    method: mutation ? "POST" : "GET",
    signal,
  });
  if (!response.ok) throw new Error("Wallet request failed.");
  return (await response.json()) as WalletSnapshot;
}
