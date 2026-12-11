// [MOCK-DEMO-INACTIVO] Integración 1 — inactivo: ninguna pantalla importa el worker MSW ni llama a
// /api/demo/*. Los datos vienen de /api/bff/* → api-gateway → servicios (mock en memoria del backend).
// Se conserva a propósito (no borrar) para reactivar los escenarios en la iteración de pruebas.
import { http, HttpResponse } from "msw/http";
import { delay } from "msw/utils/delay";
import {
  demoBalancesEndpoint,
  exampleBalances,
  type BalanceSnapshot,
} from "@/lib/balances/demo-balances";

const partial: BalanceSnapshot = {
  time: "10:45",
  wallets: {
    Sauce: { cents: 5_840_000, time: "10:45" },
    Junco: { cents: 3_440_000, time: "10:44" },
    Ceibo: null,
  },
};

export const balancesHandler = http.get(
  demoBalancesEndpoint,
  async ({ request }) => {
    const refresh =
      new URL(request.url).searchParams.get("query") === "refresh";
    await delay(900);
    return HttpResponse.json(refresh ? exampleBalances : partial);
  },
);
