import {
  demoTransfersEndpoint,
  type OwnTransfer,
  type TransferDraft,
  type TransferResult,
  type TransferScenario,
  type TransferSnapshot,
} from "./demo-transfers";

type TransferCommand =
  | {
      kind: "send";
      token: string;
      draft: TransferDraft;
      outcome: OwnTransfer["status"];
    }
  | { kind: "check"; id: string; outcome: OwnTransfer["status"] };

async function request<T>(
  scenario: TransferScenario,
  signal: AbortSignal,
  command?: TransferCommand,
): Promise<T> {
  const { startDemoWorker } = await import("#demo-worker");
  await startDemoWorker();
  signal.throwIfAborted();
  const url = new URL(demoTransfersEndpoint, window.location.origin);
  url.searchParams.set("scenario", scenario);
  const response = await fetch(url, {
    cache: "no-store",
    redirect: "error",
    method: command ? "POST" : "GET",
    headers: command && { "Content-Type": "application/json" },
    body: command && JSON.stringify(command),
    signal,
  });
  if (!response.ok) throw new Error("Transfer request failed.");
  return (await response.json()) as T;
}

export function getTransfers(scenario: TransferScenario, signal: AbortSignal) {
  return request<TransferSnapshot>(scenario, signal);
}

export function changeTransfer(
  scenario: TransferScenario,
  signal: AbortSignal,
  command: TransferCommand,
) {
  return request<TransferResult>(scenario, signal, command);
}
