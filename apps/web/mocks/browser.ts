// [MOCK-DEMO-INACTIVO] Integración 1 — inactivo: ninguna pantalla importa el worker MSW ni llama a
// /api/demo/*. Los datos vienen de /api/bff/* → api-gateway → servicios (mock en memoria del backend).
// Se conserva a propósito (no borrar) para reactivar los escenarios en la iteración de pruebas.
import { setupWorker } from "msw/browser";
import { accessHandler } from "./handlers/access";
import { balancesHandler } from "./handlers/balances";
import { movementsHandler } from "./handlers/movements";
import { transfersHandler } from "./handlers/transfers";
import { walletsHandler } from "./handlers/wallets";

let startup: Promise<ServiceWorkerRegistration | undefined> | undefined;

async function registerDemoWorker() {
  // MSW retains a rejected registration. Register first so a transient failure can be retried.
  await navigator.serviceWorker.register("/mockServiceWorker.js");
  await navigator.serviceWorker.ready;
  return setupWorker(
    accessHandler,
    balancesHandler,
    movementsHandler,
    transfersHandler,
    walletsHandler,
  ).start({
    onUnhandledFrame: "bypass",
    quiet: true,
  });
}

export function startDemoWorker() {
  startup ??= registerDemoWorker().catch((error: unknown) => {
    startup = undefined;
    throw error;
  });
  return startup;
}
