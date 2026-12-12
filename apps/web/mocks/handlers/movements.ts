// [MOCK-DEMO-INACTIVO] Integración 1 — inactivo: ninguna pantalla importa el worker MSW ni llama a
// /api/demo/*. Los datos vienen de /api/bff/* → api-gateway → servicios (mock en memoria del backend).
// Se conserva a propósito (no borrar) para reactivar los escenarios en la iteración de pruebas.
import { http, HttpResponse } from "msw/http";
import { delay } from "msw/utils/delay";
import {
  demoMovementsEndpoint,
  exampleMovements,
  movementAccount,
  type Movement,
  type MovementAccountId,
  type MovementHistory,
  type MovementWalletId,
} from "@/lib/movements/demo-movements";

const scopedMovements: Movement<MovementAccountId>[] = [
  {
    id: "IW-261130-0039",
    title: "Ingreso a Ahorros (Hard Front)",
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

    // Integración 3: Movement ya no fija los ids al catálogo demo; acá todos los datos son del catálogo demo.
    const available = (movement: Movement<MovementAccountId>) => {
      const wallet = movementAccount(movement.account)?.wallet.id;
      return wallet && !unavailableWallets.includes(wallet);
    };

    const history: MovementHistory = {
      consultedAt: retry
        ? "2026-12-01T19:01:00-03:00"
        : "2026-12-01T19:00:00-03:00",
      movements: scenario === "empty" ? [] : exampleMovements.filter(available),
      scopedMovements:
        scenario === "empty" ? [] : scopedMovements.filter(available),
      unavailableWallets,
    };
    return HttpResponse.json(history);
  },
);
