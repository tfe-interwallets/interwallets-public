import { http, HttpResponse } from "msw/http";
import { delay } from "msw/utils/delay";
import type {
  ProviderId,
  WalletAccount,
  WalletsScenario,
  WalletsSnapshot,
} from "@/app/(private)/wallets/types";

const endpoint = "/api/demo/wallets";

const initialAccounts: WalletAccount[] = [
  {
    id: "sauce-primary",
    provider: "sauce",
    providerName: "Sauce",
    accountName: "Cuenta principal",
    accountNumber: "**** 1268",
    updatedAt: "10:45",
    balance: "$ 5.840.000",
    status: "connected",
    capabilities: ["Consultar saldos", "Consultar movimientos"],
  },
  {
    id: "junco-primary",
    provider: "junco",
    providerName: "Junco",
    accountName: "Cuenta principal",
    accountNumber: "**** 4821",
    updatedAt: "10:45",
    balance: "$ 3.440.000",
    status: "attention",
    capabilities: ["Consultar saldos", "Consultar movimientos"],
  },
  {
    id: "ceibo-primary",
    provider: "ceibo",
    providerName: "Ceibo",
    accountName: "Cuenta principal",
    accountNumber: "**** 6734",
    updatedAt: "10:45",
    balance: "$ 3.260.000",
    status: "connected",
    capabilities: ["Consultar saldos", "Consultar movimientos"],
  },
];

let accounts = initialAccounts;
const failedOperations = new Set<string>();

function scenarioOf(value: string | null): WalletsScenario {
  const allowed: WalletsScenario[] = [
    "empty",
    "partial",
    "error",
    "link-error",
    "revoke-error",
    "reauthorize-error",
  ];
  return allowed.includes(value as WalletsScenario)
    ? (value as WalletsScenario)
    : "default";
}

function snapshot(scenario: WalletsScenario): WalletsSnapshot {
  return {
    accounts:
      scenario === "empty" ? [] : accounts.map((account) => ({ ...account })),
    partial: scenario === "partial",
  };
}

export const walletsHandlers = [
  http.get(endpoint, async ({ request }) => {
    const scenario = scenarioOf(
      new URL(request.url).searchParams.get("scenario"),
    );
    await delay(650);
    if (scenario === "error") return new HttpResponse(null, { status: 503 });
    return HttpResponse.json(snapshot(scenario));
  }),
  http.post<{ operation: string }, { accountId: string; scenario?: string }>(
    `${endpoint}/:operation`,
    async ({ params, request }) => {
      const { accountId, scenario: scenarioValue } = await request.json();
      const operation = params.operation;
      const scenario = scenarioOf(scenarioValue ?? null);
      await delay(850);

      if (
        (operation === "link" && scenario === "link-error") ||
        (operation === "revoke" && scenario === "revoke-error") ||
        (operation === "reauthorize" && scenario === "reauthorize-error")
      ) {
        const failureKey = `${scenario}:${operation}`;
        if (!failedOperations.has(failureKey)) {
          failedOperations.add(failureKey);
          return new HttpResponse(null, { status: 503 });
        }
      }

      if (operation === "link") {
        if (scenario === "empty") accounts = [];
        const provider = accountId as ProviderId;
        if (!accounts.some((account) => account.provider === provider)) {
          const providers = {
            sauce: ["Sauce", "S", "$ 5.840.000", "**** 1268"],
            junco: ["Junco", "J", "$ 3.440.000", "**** 4821"],
            ceibo: ["Ceibo", "C", "$ 3.260.000", "**** 6734"],
          } as const;
          const [providerName, , balance, accountNumber] = providers[provider];
          accounts = [
            ...accounts,
            {
              id: `${provider}-primary`,
              provider,
              providerName,
              accountName: "Cuenta principal",
              accountNumber,
              updatedAt: "10:46",
              balance,
              status: "connected",
              capabilities: ["Consultar saldos", "Consultar movimientos"],
            },
          ];
        }
      } else if (operation === "revoke") {
        accounts = accounts.filter((account) => account.id !== accountId);
      } else if (operation === "reauthorize") {
        accounts = accounts.map((account) =>
          account.id === accountId
            ? { ...account, status: "connected" }
            : account,
        );
      } else {
        return new HttpResponse(null, { status: 404 });
      }

      return HttpResponse.json({ status: "success" });
    },
  ),
];
