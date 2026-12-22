import { toMovementView, type QueryMovementHistory } from "./query-movements";

/** Static example for the quick guide (contract v2, synthetic data aligned with the mock of query-service). */
const exampleResponse: QueryMovementHistory = {
  consultedAt: "2026-12-01T19:00:00-03:00",
  accounts: [
    {
      accountId: "00000000-0000-4000-8000-00000000a001",
      providerId: "sim-a",
      providerName: "Simulador A",
      maskedRef: "****0001",
      currency: "ARS",
    },
    {
      accountId: "00000000-0000-4000-8000-00000000b001",
      providerId: "sim-b",
      providerName: "Simulador B",
      maskedRef: "****0001",
      currency: "USD",
    },
  ],
  movements: [
    {
      id: "xicCqRAWlTp7NSXteYOYSx8TbEj5c_EwnZwlFUdrN3c",
      accountId: "00000000-0000-4000-8000-00000000a001",
      title: "Depósito",
      kind: "credit",
      status: "completed",
      occurredAt: "2026-12-01T18:42:00-03:00",
      cents: 50_000,
      currency: "ARS",
    },
    {
      id: "h0D0A6B4Aklao9PBlL6tVcSv1GwipdMsQkbPoxN1DtI",
      accountId: "00000000-0000-4000-8000-00000000b001",
      title: "Pago de servicio",
      kind: "debit",
      status: "completed",
      occurredAt: "2026-12-01T12:10:00-03:00",
      cents: -2_500,
      currency: "USD",
    },
    {
      id: "AUlvqrGA7Zoca-ZbOFoRmi8TKfwptGRUAOg_jAh-vKo",
      accountId: "00000000-0000-4000-8000-00000000a001",
      title: "Compra en comercio",
      kind: "debit",
      status: "completed",
      occurredAt: "2026-11-30T20:05:00-03:00",
      cents: -12_050,
      currency: "ARS",
    },
  ],
  unavailableProviders: [],
};

export const exampleMovementView = toMovementView(exampleResponse);
