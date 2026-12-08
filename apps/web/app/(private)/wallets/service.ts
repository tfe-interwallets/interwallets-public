import type {
  ProviderId,
  WalletOperation,
  WalletsScenario,
  WalletsSnapshot,
} from "./types";

const endpoint = "/api/demo/wallets";

export class WalletsError extends Error {
  constructor(message = "No pudimos completar la operación.") {
    super(message);
    this.name = "WalletsError";
  }
}

async function readResponse<T>(response: Response): Promise<T> {
  if (!response.ok) throw new WalletsError();
  return (await response.json()) as T;
}

export async function getWallets(
  scenario: WalletsScenario,
  signal: AbortSignal,
): Promise<WalletsSnapshot> {
  const response = await fetch(`${endpoint}?scenario=${scenario}`, { signal });
  return readResponse<WalletsSnapshot>(response);
}

export async function runWalletOperation(
  operation: WalletOperation,
  accountId: string | ProviderId,
  scenario: WalletsScenario,
  signal: AbortSignal,
): Promise<void> {
  const response = await fetch(`${endpoint}/${operation}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ accountId, scenario }),
    signal,
  });
  await readResponse<unknown>(response);
}
