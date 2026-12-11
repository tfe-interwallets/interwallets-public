// [MOCK-DEMO-INACTIVO] Integración 1 — inactivo: ninguna pantalla importa el worker MSW ni llama a
// /api/demo/*. Los datos vienen de /api/bff/* → api-gateway → servicios (mock en memoria del backend).
// Se conserva a propósito (no borrar) para reactivar los escenarios en la iteración de pruebas.
export function startDemoWorker(): never {
  throw new Error("Demo data requires a browser.");
}
