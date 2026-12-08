import { http, HttpResponse } from "msw";
import { delay } from "msw/utils/delay";
import { walletBalances } from "@/lib/wallets/demo-wallets";
import {
  demoTransfersEndpoint,
  nextTransferRecord,
  ownTransfer,
  transferAccounts,
  transferOutcome,
  type OwnTransfer,
  type TransferDraft,
  type TransferSnapshot,
} from "@/lib/transfers/demo-transfers";

function seed(
  id: string,
  when: string,
  account: TransferDraft["account"],
  destination: TransferDraft["destination"],
  cents: number,
  status: OwnTransfer["status"],
) {
  return ownTransfer(
    id,
    `${when}:00-03:00`,
    { account, destination, cents },
    status,
    status === "rejected" ? "provider" : undefined,
  );
}

const seedHistory = [
  seed(
    "IW-261201-0042",
    "2026-12-01T12:08",
    "sauce-main",
    "junco-savings",
    1_250_000,
    "pending",
  ),
  seed(
    "IW-261130-0038",
    "2026-11-30T20:14",
    "ceibo-main",
    "sauce-main",
    800_000,
    "rejected",
  ),
  seed(
    "IW-261128-0036",
    "2026-11-28T10:26",
    "junco-main",
    "ceibo-main",
    540_000,
    "completed",
  ),
  seed(
    "IW-261127-0033",
    "2026-11-27T15:42",
    "ceibo-main",
    "sauce-main",
    625_000,
    "completed",
  ),
  seed(
    "IW-261125-0029",
    "2026-11-25T17:31",
    "sauce-main",
    "junco-main",
    310_000,
    "completed",
  ),
];

type TransferState = TransferSnapshot & { tokens: Record<string, string> };
const states = new Map<string, TransferState>();

function readState(key: string, scenario: string | null): TransferState {
  const cached = states.get(key);
  if (cached) return cached;
  try {
    const saved = sessionStorage.getItem(key);
    if (saved) return JSON.parse(saved) as TransferState;
  } catch {
    // The demo can still operate in memory.
  }
  return {
    balances:
      scenario === "single"
        ? { "sauce-main": walletBalances["sauce-main"] }
        : { ...walletBalances },
    history: scenario === "complete" ? seedHistory : [],
    tokens: {},
  };
}

function saveState(key: string, state: TransferState) {
  states.set(key, state);
  try {
    sessionStorage.setItem(key, JSON.stringify(state));
  } catch {
    // Keep the current page usable when storage is blocked.
  }
}

function publicSnapshot({
  balances,
  history,
}: TransferState): TransferSnapshot {
  return { balances, history };
}

export const transfersHandler = http.all(
  demoTransfersEndpoint,
  async ({ request }) => {
    const requested = new URL(request.url).searchParams.get("scenario");
    const scenario =
      requested === "empty" || requested === "single" ? requested : "complete";
    const key = `interwallets.transfers.v1.${scenario}`;
    if (request.method === "GET") {
      await delay(480);
      return HttpResponse.json(publicSnapshot(readState(key, scenario)));
    }
    if (request.method !== "POST")
      return new HttpResponse(null, { status: 405 });

    const input = (await request.json()) as {
      kind?: string;
      token?: string;
      draft?: TransferDraft;
      id?: string;
      outcome?: unknown;
    } | null;
    const outcome = transferOutcome(input?.outcome);
    if (!input || !outcome) return new HttpResponse(null, { status: 400 });
    await delay(input.kind === "send" ? 1050 : 820);
    if (request.signal.aborted) return new HttpResponse(null, { status: 499 });

    const current = readState(key, scenario);
    let next = current;
    let transfer: OwnTransfer;
    if (input.kind === "send") {
      const { draft, token } = input;
      if (
        !draft ||
        typeof token !== "string" ||
        !/^[\da-f-]{36}$/i.test(token) ||
        !transferAccounts.includes(draft.account) ||
        !transferAccounts.includes(draft.destination) ||
        draft.account === draft.destination ||
        !Number.isSafeInteger(draft.cents) ||
        draft.cents <= 0
      ) {
        return new HttpResponse(null, { status: 400 });
      }
      const previous = current.history.find(
        ({ id }) => id === current.tokens[token],
      );
      if (previous)
        return HttpResponse.json({
          snapshot: publicSnapshot(current),
          transfer: previous,
        });
      const balance = current.balances[draft.account];
      const target = current.balances[draft.destination];
      if (balance === undefined || target === undefined)
        return new HttpResponse(null, { status: 409 });
      const { reference, occurredAt } = nextTransferRecord(
        Object.keys(current.tokens).length,
      );
      const status = draft.cents > balance ? "rejected" : outcome;
      transfer = ownTransfer(
        reference,
        occurredAt,
        draft,
        status,
        status === "rejected" ? "balance" : undefined,
      );
      const balances = { ...current.balances };
      if (status !== "rejected")
        balances[draft.account] = balance - draft.cents;
      if (status === "completed")
        balances[draft.destination] = target + draft.cents;
      next = {
        balances,
        history: [transfer, ...current.history],
        tokens: { ...current.tokens, [token]: reference },
      };
    } else if (input.kind === "check") {
      const record = current.history.find(({ id }) => id === input.id);
      if (!record) return new HttpResponse(null, { status: 404 });
      transfer = record;
      if (record.status === "pending" && outcome !== "pending") {
        transfer = {
          ...record,
          status: outcome,
          rejection: outcome === "rejected" ? "provider" : undefined,
        };
        const credited =
          outcome === "completed" ? record.destination : record.account;
        next = {
          ...current,
          balances: {
            ...current.balances,
            [credited]: (current.balances[credited] ?? 0) + record.cents,
          },
          history: current.history.map((item) =>
            item.id === record.id ? transfer : item,
          ),
        };
      }
    } else {
      return new HttpResponse(null, { status: 400 });
    }

    if (next !== current) saveState(key, next);
    return HttpResponse.json({ snapshot: publicSnapshot(next), transfer });
  },
);
