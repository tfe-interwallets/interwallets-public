// [MOCK-DEMO-INACTIVO] Integración 1 — inactivo: ninguna pantalla importa el worker MSW ni llama a
// /api/demo/*. Los datos vienen de /api/bff/* → api-gateway → servicios (mock en memoria del backend).
// Se conserva a propósito (no borrar) para reactivar los escenarios en la iteración de pruebas.
import { http, HttpResponse } from "msw/http";
import { delay } from "msw/utils/delay";
import { demoSessionEndpoint, type Credentials } from "@/lib/access/session";

let simulatedOutage = true;

export const accessHandler = http.post<never, Credentials>(
  demoSessionEndpoint,
  async ({ request }) => {
    const credentials = await request.json();
    await delay(800);

    const email = credentials.email.trim().toLowerCase();
    const recoverable = email === "demora@example.test";

    if (
      credentials.password !== "DemoMaiz26" ||
      (email !== "ana@ejemplo.com" && !recoverable)
    ) {
      return new HttpResponse(null, { status: 401 });
    }

    if (recoverable && simulatedOutage) {
      simulatedOutage = false;
      return new HttpResponse(null, { status: 503 });
    }

    return HttpResponse.json({ status: "success" });
  },
);
