import { http, HttpResponse } from "msw/http";
import { delay } from "msw/utils/delay";
import {
  demoMovementsEndpoint,
  movementAccount,
  type Movement,
  type MovementHistory,
  type MovementWalletId,
} from "@/lib/movements/demo-movements";

const movements: Movement[] = [
  {
    id: "IW-261201-0044",
    title: "Transferencia recibida",
    kind: "received",
    account: "sauce-main",
    occurredAt: "2026-12-01T18:42:00-03:00",
    status: "completed",
    cents: 2_850_000,
  },
  {
    id: "IW-261201-0043",
    title: "Pago de internet",
    kind: "service",
    account: "junco-main",
    occurredAt: "2026-12-01T16:20:00-03:00",
    status: "completed",
    cents: -1_485_000,
  },
  {
    id: "IW-261201-0042",
    title: "Envío a Junco",
    kind: "transfer",
    account: "sauce-main",
    destination: "junco-main",
    occurredAt: "2026-12-01T12:08:00-03:00",
    status: "pending",
    cents: -1_250_000,
  },
  {
    id: "IW-261130-0041",
    title: "Envío a Sauce",
    kind: "transfer",
    account: "ceibo-main",
    destination: "sauce-main",
    occurredAt: "2026-11-30T20:14:00-03:00",
    status: "rejected",
    cents: -800_000,
  },
  {
    id: "IW-261130-0040",
    title: "Ingreso a billetera",
    kind: "credit",
    account: "ceibo-main",
    occurredAt: "2026-11-30T10:35:00-03:00",
    status: "completed",
    cents: 3_420_000,
  },
];

const scopedMovements: Movement[] = [
  {
    id: "IW-261130-0039",
    title: "Ingreso a Ahorros",
    kind: "credit",
    account: "junco-savings",
    occurredAt: "2026-11-30T10:35:00-03:00",
    status: "completed",
    cents: 1_000_000,
  },
];

export const movementsHandler = http.get(
  demoMovementsEndpoint,
  async ({ request }) => {
    const query = new URL(request.url).searchParams;
    const retry = query.has("retry");
    const scenario = query.get("scenario");
    await delay(retry ? 950 : 700);

    let unavailableWallets: MovementWalletId[] = [];
    if (!retry && scenario === "partial") unavailableWallets = ["junco"];
    if (!retry && scenario === "error")
      unavailableWallets = ["sauce", "junco", "ceibo"];

    const available = (movement: Movement) => {
      const wallet = movementAccount(movement.account)?.wallet.id;
      return wallet && !unavailableWallets.includes(wallet);
    };

    const history: MovementHistory = {
      consultedAt: retry
        ? "2026-12-01T19:01:00-03:00"
        : "2026-12-01T19:00:00-03:00",
      movements: scenario === "empty" ? [] : movements.filter(available),
      scopedMovements:
        scenario === "empty" ? [] : scopedMovements.filter(available),
      unavailableWallets,
    };
    return HttpResponse.json(history);
  },
);
