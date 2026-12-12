import type { BalanceSnapshot } from "./types";

/**
 * Static example for the quick guide (contract v2). Synthetic data aligned with the seeds of sim-a and sim-b:
 * several currencies and one LEDGER provider, so the guide shows totals per currency and balance type.
 */
export const exampleBalanceSnapshot: BalanceSnapshot = {
  consultedAt: "2026-12-01T19:00:00-03:00",
  providers: [
    {
      providerId: "sim-a",
      name: "Simulador A",
      status: "ok",
      accounts: [
        {
          accountId: "00000000-0000-4000-8000-00000000a001",
          maskedRef: "****0001",
          currency: "ARS",
          balanceType: "AVAILABLE",
          cents: 125_075,
          updatedAt: "2026-12-01T18:55:00-03:00",
          stale: false,
        },
        {
          accountId: "00000000-0000-4000-8000-00000000a002",
          maskedRef: "****0002",
          currency: "USD",
          balanceType: "AVAILABLE",
          cents: 48_000,
          updatedAt: "2026-12-01T18:55:00-03:00",
          stale: false,
        },
      ],
    },
    {
      providerId: "sim-b",
      name: "Simulador B",
      status: "ok",
      accounts: [
        {
          accountId: "00000000-0000-4000-8000-00000000b001",
          maskedRef: "****0001",
          currency: "USD",
          balanceType: "LEDGER",
          cents: 987_654,
          updatedAt: "2026-12-01T18:50:00-03:00",
          stale: false,
        },
      ],
    },
  ],
  totals: [
    {
      currency: "ARS",
      balanceType: "AVAILABLE",
      cents: 125_075,
      complete: true,
    },
    {
      currency: "USD",
      balanceType: "AVAILABLE",
      cents: 48_000,
      complete: true,
    },
    { currency: "USD", balanceType: "LEDGER", cents: 987_654, complete: true },
  ],
};
