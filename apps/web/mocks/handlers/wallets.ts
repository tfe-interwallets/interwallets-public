// [MOCK-DEMO-INACTIVO] Integración 1 — inactivo: ninguna pantalla importa el worker MSW ni llama a
// /api/demo/*. Los datos vienen de /api/bff/* → api-gateway → servicios (mock en memoria del backend).
// Se conserva a propósito (no borrar) para reactivar los escenarios en la iteración de pruebas.
import { http, HttpResponse } from "msw";
import { delay } from "msw/utils/delay";
import {
  demoSyncTime,
  demoWalletsEndpoint,
  walletAccountBalance,
  walletProviders,
  type WalletConnection,
  type WalletSnapshot,
} from "@/lib/wallets/demo-wallets";

const current = new Map<string, WalletConnection[]>();

function readConnections(key: string, empty: boolean, expanded: boolean) {
  const fallback = current.get(key);
  if (fallback) return fallback;
  try {
    const saved = sessionStorage.getItem(key);
    if (saved) return JSON.parse(saved) as WalletConnection[];
  } catch {
    // Keep the demo usable when session storage is unavailable.
  }
  if (empty) return [];
  return walletProviders.map<WalletConnection>((provider) => ({
    id: provider.id,
    status: "linked",
    accounts: (expanded
      ? provider.accounts
      : provider.accounts.slice(0, 1)
    ).map(({ id }) => id),
  }));
}

function writeConnections(key: string, connections: WalletConnection[]) {
  current.set(key, connections);
  try {
    sessionStorage.setItem(key, JSON.stringify(connections));
  } catch {
    // The in-memory state still serves requests on the current page.
  }
}

function snapshot(connections: WalletConnection[], partial: boolean) {
  return HttpResponse.json({
    connections,
    unavailable:
      partial &&
      connections.some(
        ({ id, status }) => id === "junco" && status === "linked",
      )
        ? ["junco"]
        : [],
    // Integración 1 — contract extension (WalletSnapshot.syncedAt / balances) so this inactive mock
    // still matches what consent-service returns if it is ever reactivated.
    syncedAt: demoSyncTime,
    balances: Object.fromEntries(
      connections.flatMap((connection) =>
        connection.accounts.map((account) => [
          account,
          walletAccountBalance(account, connection),
        ]),
      ),
    ),
  } satisfies WalletSnapshot);
}

export const walletsHandler = http.all(
  demoWalletsEndpoint,
  async ({ request }) => {
    const params = new URL(request.url).searchParams;
    const scenario = params.get("scenario");
    const expanded = params.get("accounts") === "all";
    const refreshed = params.has("refresh");
    const key = `interwallets.wallets.${scenario === "empty" ? "empty" : "default"}${expanded ? ".all" : ""}`;

    if (request.method === "GET") {
      await delay(700);
      if (scenario === "error" && !refreshed)
        return new HttpResponse(null, { status: 503 });
      return snapshot(
        readConnections(key, scenario === "empty", expanded),
        scenario === "partial" && !refreshed,
      );
    }

    if (request.method !== "POST")
      return new HttpResponse(null, { status: 405 });
    const provider = walletProviders.find(
      ({ id }) => id === params.get("provider"),
    );
    const operation = params.get("operation");

    await delay(850);
    if (request.signal.aborted) return new HttpResponse(null, { status: 499 });
    if (params.has("fail")) return new HttpResponse(null, { status: 503 });

    const connections = readConnections(key, scenario === "empty", expanded);
    const entry = connections.find(({ id }) => id === provider?.id);
    const allowed =
      (operation === "link" && !entry) ||
      (operation === "revoke" && entry?.status === "linked") ||
      (operation === "reactivate" && entry?.status === "revoked");
    if (!provider || !allowed) return new HttpResponse(null, { status: 409 });

    const changed: WalletConnection = {
      id: provider.id,
      status: operation === "revoke" ? "revoked" : "linked",
      accounts: entry?.accounts ?? provider.accounts.map(({ id }) => id),
    };
    const next = [
      ...connections.filter(({ id }) => id !== provider.id),
      changed,
    ];
    writeConnections(key, next);
    return snapshot(next, scenario === "partial" && !refreshed);
  },
);
