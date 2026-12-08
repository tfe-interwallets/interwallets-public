import {
  demoMovementsEndpoint,
  type MovementHistory,
  type MovementScenario,
} from "./demo-movements";

export async function getMovements(
  signal: AbortSignal,
  scenario: MovementScenario,
  retry: boolean,
): Promise<MovementHistory> {
  const { startDemoWorker } = await import("#demo-worker");
  await startDemoWorker();
  signal.throwIfAborted();

  const url = new URL(demoMovementsEndpoint, window.location.origin);
  if (scenario !== "complete") url.searchParams.set("scenario", scenario);
  if (retry) url.searchParams.set("retry", "1");

  const response = await fetch(url, {
    cache: "no-store",
    redirect: "error",
    signal,
  });

  if (!response.ok) {
    throw new Error("Movement history query failed.");
  }

  return (await response.json()) as MovementHistory;
}
