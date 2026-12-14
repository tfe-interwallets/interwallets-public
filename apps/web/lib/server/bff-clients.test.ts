// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, describe, expect, it, vi } from "vitest";

const bffFetch = vi.hoisted(() => vi.fn());
vi.mock("@/lib/bff", () => ({ bffFetch }));

import { exampleMovementView } from "@/lib/movements/example-movements";
import { getMovements } from "@/lib/movements/get-movements";
import {
  checkTransfer,
  getTransfers,
  sendTransfer,
} from "@/lib/transfers/request-transfers";
import {
  exampleLinkProvider,
  exampleWalletView,
} from "@/lib/wallets/example-wallets";
import { changeWallet, getWallets } from "@/lib/wallets/request-wallets";

const signal = new AbortController().signal;

afterEach(() => bffFetch.mockReset());

describe("wallet requests", () => {
  it("joins the providers with the balances", async () => {
    bffFetch.mockImplementation(async (path: string) =>
      path === "providers"
        ? { providers: [], unavailable: ["sim-c"] }
        : { total: 1 },
    );

    await expect(getWallets(signal)).resolves.toEqual({
      providers: [],
      unavailable: ["sim-c"],
      balances: { total: 1 },
    });
  });

  it("still shows the providers when the balances fail", async () => {
    bffFetch.mockImplementation(async (path: string) => {
      if (path === "balances") throw new Error("query down");
      return { providers: [], unavailable: [] };
    });

    await expect(getWallets(signal)).resolves.toMatchObject({
      balances: null,
    });
  });

  it("does not hide the balances failure when the request was aborted", async () => {
    const controller = new AbortController();
    bffFetch.mockImplementation(async (path: string) => {
      if (path === "balances") {
        controller.abort();
        throw new Error("aborted");
      }
      return { providers: [], unavailable: [] };
    });

    await expect(getWallets(controller.signal)).rejects.toBeDefined();
  });

  it.each([
    ["link", "POST", "providers/sim%20a/link"],
    ["revoke", "DELETE", "providers/sim%20a/link"],
    ["renew", "POST", "providers/sim%20a/link/renew"],
  ] as const)(
    "runs %s with %s and reads the screen again",
    async (operation, method, path) => {
      bffFetch.mockResolvedValue({ providers: [], unavailable: [] });

      await changeWallet("sim a", operation, signal);

      expect(bffFetch).toHaveBeenNthCalledWith(1, path, { method, signal });
      expect(bffFetch).toHaveBeenCalledWith("providers", { signal });
    },
  );

  it("offers a static example with two unlinked providers", () => {
    expect(exampleWalletView.providers.map(({ status }) => status)).toEqual([
      "not_linked",
      "not_linked",
    ]);
    expect(exampleLinkProvider.id).toBe("sim-b");
  });
});

describe("transfer requests", () => {
  it("reads the transfer history", async () => {
    bffFetch.mockResolvedValue({ transfers: [] });

    await getTransfers(signal);

    expect(bffFetch).toHaveBeenCalledWith("transfers", { signal });
  });

  it("sends a transfer with its idempotency key", async () => {
    const draft = { from: "a", to: "b", cents: 100 } as never;

    await sendTransfer(draft, "token-1", signal);

    expect(bffFetch).toHaveBeenCalledWith("transfers", {
      method: "POST",
      body: draft,
      headers: { "Idempotency-Key": "token-1" },
      signal,
    });
  });

  it("checks a pending transfer", async () => {
    await checkTransfer("IW/1", signal);

    expect(bffFetch).toHaveBeenCalledWith("transfers/IW%2F1/check", {
      method: "POST",
      signal,
    });
  });
});

describe("movement requests", () => {
  it("turns the query-service history into the movement view", async () => {
    const response = {
      consultedAt: "2026-12-01T19:00:00-03:00",
      accounts: [
        {
          accountId: "00000000-0000-4000-8000-00000000a001",
          providerId: "sim-a",
          providerName: "Simulador A",
          maskedRef: "****0001",
          currency: "ARS",
        },
      ],
      movements: [],
      unavailableProviders: [],
    };
    bffFetch.mockResolvedValue(response);

    const view = await getMovements(signal);

    expect(bffFetch).toHaveBeenCalledWith("movements", { signal });
    expect(view.catalog).toEqual([exampleMovementView.catalog[0]]);
  });
});
