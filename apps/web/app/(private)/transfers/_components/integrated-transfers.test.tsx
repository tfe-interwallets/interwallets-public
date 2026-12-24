// @vitest-environment jsdom
import { act } from "react";
import { createRoot, type Root } from "react-dom/client";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { requestStepUp } from "@/lib/access/step-up";
import { bffFetch, BffError } from "@/lib/bff";
import type { Transfer } from "@/lib/transfers/types";
import { IntegratedTransfers } from "./integrated-transfers";

vi.mock("@/lib/access/step-up", () => ({ requestStepUp: vi.fn() }));
vi.mock("@/lib/bff", async (original) => ({
  ...(await original<typeof import("@/lib/bff")>()),
  bffFetch: vi.fn(),
}));

const api = vi.mocked(bffFetch);
const storage = "iw.transfer.pending";
const draft = { account: "a", destination: "b", cents: 10050 };
const intent = {
  ...draft,
  currency: "ARS",
  intentId: "intent",
  expiresAt: "2030-01-01T00:00:00Z",
};
const transfer: Transfer = {
  ...draft,
  id: "order",
  status: "completed",
  currency: "ARS",
  occurredAt: "2026-12-14T18:00:00Z",
};
const result = { transfer, snapshot: { history: [transfer] } };
const accounts = [
  { id: "a", currency: "ARS", maskedRef: "****001", providerCode: "A" },
  { id: "b", currency: "ARS", maskedRef: "****002", providerCode: "B" },
  { id: "c", currency: "USD", maskedRef: "****003", providerCode: "B" },
];

let root: Root;
let host: HTMLDivElement;
let history: Transfer[];
let failure: number | undefined;

beforeEach(() => {
  vi.stubGlobal("IS_REACT_ACT_ENVIRONMENT", true);
  host = document.createElement("div");
  document.body.appendChild(host);
  root = createRoot(host);
  history = [];
  failure = undefined;
  api.mockImplementation(async (path, options) => {
    if (path === "transfers/accounts") return accounts;
    if (path === "transfers/intents")
      return { ...intent, ...(options?.body as object) };
    if (path === "transfers" && !options?.method) return { history };
    if (path === "balances")
      return {
        providers: [
          {
            status: "ok",
            accounts: [
              {
                accountId: "a",
                currency: "ARS",
                balanceType: "AVAILABLE",
                maskedRef: "****001",
                cents: 400,
                updatedAt: transfer.occurredAt,
              },
              {
                accountId: "b",
                currency: "ARS",
                balanceType: "LEDGER",
                maskedRef: "****002",
                cents: null,
                stale: true,
              },
            ],
          },
        ],
      };
    if (path === "movements") return { unavailableProviders: [] };
    if (failure) throw new BffError(failure, undefined);
    return result;
  });
});

afterEach(async () => {
  await act(async () => root.unmount());
  host.remove();
  sessionStorage.clear();
  vi.useRealTimers();
  vi.resetAllMocks();
  vi.unstubAllGlobals();
});

async function render(owner = "owner") {
  await act(async () => root.render(<IntegratedTransfers owner={owner} />));
}

async function click(label: string) {
  const button = Array.from(host.querySelectorAll("button")).find(
    (b) => b.textContent === label,
  );
  if (!button) throw new Error("Missing button " + label);
  await act(async () => button.click());
}

async function change(
  field: HTMLSelectElement | HTMLInputElement,
  value: string,
) {
  await act(async () => {
    const setter = Object.getOwnPropertyDescriptor(
      Object.getPrototypeOf(field),
      "value",
    )?.set;
    setter?.call(field, value);
    field.dispatchEvent(
      new Event(field instanceof HTMLInputElement ? "input" : "change", {
        bubbles: true,
      }),
    );
  });
}

function restore() {
  sessionStorage.setItem(
    storage,
    JSON.stringify({ owner: "owner", key: "key", intent }),
  );
}

describe("integrated transfers", () => {
  it("warns against a second transfer until verification settles", async () => {
    restore();
    await render();
    const pending = { ...transfer, status: "pending" };
    api.mockResolvedValueOnce({
      transfer: pending,
      snapshot: { history: [pending] },
    });
    await click("Confirmar transferencia");
    const notice = host.querySelector('[role="status"]')!;
    expect(notice.textContent).toContain("Pendiente de verificación");
    expect(notice.textContent).toContain("No vuelvas a enviar");
    expect(host.querySelector("article")?.textContent).toContain(
      "No vuelvas a enviar",
    );
    expect(sessionStorage.getItem(storage)).toBeNull();
    await click("Consultar estado");
    expect(notice.textContent).toContain("Completada");
    expect(host.textContent).not.toContain("No vuelvas a enviar");
  });

  it("announces the reason when the provider rejects the debit", async () => {
    restore();
    await render();
    const rejected = { ...transfer, status: "rejected", rejection: "balance" };
    api.mockResolvedValueOnce({
      transfer: rejected,
      snapshot: { history: [rejected] },
    });
    await click("Confirmar transferencia");
    expect(host.querySelector('[role="status"]')?.textContent).toContain(
      "Saldo insuficiente",
    );
  });

  it.each([
    ["completed", "Completada", "bg-success"],
    ["pending", "No vuelvas a enviar", "bg-warning"],
    ["rejected", "Rechazada", "bg-destructive-surface"],
  ])(
    "keeps the %s result and its color when balances cannot be refreshed",
    async (status, text, color) => {
      restore();
      await render();
      const settled = { ...transfer, status };
      const respond = api.getMockImplementation()!;
      api.mockImplementation(async (path, options) => {
        if (path === "balances") return {};
        if (path === "transfers" && options?.method)
          return { transfer: settled, snapshot: { history: [settled] } };
        return respond(path, options);
      });
      await click("Confirmar transferencia");
      const notice = host.querySelector('[role="status"]')!;
      expect(notice.textContent).toContain(text);
      expect(notice.textContent).toContain("No pudimos actualizar los saldos");
      expect(notice.classList.contains(color)).toBe(true);
    },
  );

  it("filters destinations, validates cents and sends the reviewed intent once", async () => {
    await render();
    const [source, target] = host.querySelectorAll("select");
    const input = host.querySelector("input")!;
    await change(source, "c");
    expect(target.disabled).toBe(true);
    expect(host.textContent).toContain("habilitada en USD");
    await change(source, "a");
    expect(Array.from(target.options, (o) => o.value)).toEqual(["", "b"]);
    await change(target, "b");
    await change(input, "100.999");
    expect(host.querySelector("[role=alert]")).toBeTruthy();
    await change(input, "100,50");
    await click("Revisar transferencia");
    const saved = JSON.parse(sessionStorage.getItem(storage)!);
    expect(saved.intent).toMatchObject(intent);
    await click("Confirmar transferencia");
    expect(api).toHaveBeenCalledWith(
      "transfers",
      expect.objectContaining({
        method: "POST",
        body: expect.objectContaining({ ...draft, intentId: "intent" }),
        headers: { "Idempotency-Key": saved.key },
      }),
    );
    expect(sessionStorage.getItem(storage)).toBeNull();
    for (const label of [
      "Completada",
      "Disponible",
      "Contable",
      "Dato antiguo",
      "Ver movimientos actualizados",
    ]) {
      expect(host.textContent).toContain(label);
    }
  });

  it("restores a review, supports cancellation and clears another owner's data", async () => {
    restore();
    await render();
    await click("Cancelar");
    expect(sessionStorage.getItem(storage)).toBeNull();
    restore();
    await render("other");
    expect(sessionStorage.getItem(storage)).toBeNull();
    expect(host.querySelector("form")).toBeTruthy();
  });

  it.each([
    [400, "saldo disponible"],
    [409, "intención venció"],
    [503, "No vuelvas a enviar"],
  ] as const)("keeps the key after HTTP %i", async (status, message) => {
    restore();
    failure = status;
    await render();
    await click("Confirmar transferencia");
    expect(host.textContent).toContain(message);
    expect(JSON.parse(sessionStorage.getItem(storage)!)).toMatchObject({
      key: "key",
      attempted: true,
    });
    failure = undefined;
    await click("Consultar o reintentar con la misma clave");
    expect(host.textContent).toContain("Completada");
  });

  it.each([
    ["insufficient_funds", "Saldo insuficiente"],
    ["account_unavailable", "Revisá los permisos en Billeteras"],
    ["currency_mismatch", "misma moneda"],
    ["same_account", "cuentas distintas"],
    ["unsupported_provider", "no admite transferencias"],
    ["balance_unavailable", "No pudimos verificar el saldo"],
    ["private_details", "Revisá las cuentas"],
  ])(
    "shows safe feedback for %s without leaking upstream text",
    async (code, expected) => {
      restore();
      await render();
      api.mockRejectedValueOnce(new BffError(400, code));
      await click("Confirmar transferencia");
      const notice = host.querySelector('[role="status"]')?.textContent;
      expect(notice).toContain(expected);
      expect(notice).not.toContain(code);
      expect(notice).not.toContain("No recibimos confirmación");
    },
  );

  it("requests step-up and preserves the review on 403", async () => {
    restore();
    failure = 403;
    await render();
    await click("Confirmar transferencia");
    expect(requestStepUp).toHaveBeenCalledWith("/transfers");
    await click("Cerrar revisión");
    expect(host.querySelector("form")).toBeTruthy();
  });

  it.each([400, 409, 503])(
    "does not suggest a new payment when a status check returns %i",
    async (status) => {
      history = [{ ...transfer, status: "pending" }];
      failure = status;
      await render();
      await click("Consultar estado");
      expect(host.querySelector('[role="status"]')?.textContent).toContain(
        "No pudimos consultar el estado",
      );
      expect(host.textContent).not.toContain("misma revisión");
    },
  );

  it("distinguishes a failed review from an unconfirmed payment", async () => {
    await render();
    const [source, target] = host.querySelectorAll("select");
    await change(source, "a");
    await change(target, "b");
    await change(host.querySelector("input")!, "100");
    api.mockRejectedValueOnce(new BffError(503, undefined));
    await click("Revisar transferencia");
    expect(host.textContent).toContain("No se envió ninguna transferencia");
    expect(sessionStorage.getItem(storage)).toBeNull();
  });

  it("can reauthorize the same order, then query its status manually", async () => {
    history = [{ ...transfer, status: "pending", nextAction: "RECONFIRM" }];
    await render();
    await click("Revisar para reanudar");
    expect(JSON.parse(sessionStorage.getItem(storage)!).intent.orderId).toBe(
      "order",
    );
    await click("Cancelar");
    await click("Consultar estado");
    expect(api).toHaveBeenCalledWith("transfers/order/check", {
      method: "POST",
    });
    expect(host.textContent).toContain("Completada");
  });

  it("refreshes a pending transfer and stops polling when it settles", async () => {
    vi.useFakeTimers();
    history = [{ ...transfer, status: "pending", nextAction: "RENEW" }];
    await render();
    expect(host.textContent).toContain("Renovar permiso");
    expect(host.textContent).toContain("No vuelvas a enviar");
    history = [transfer];
    await act(async () =>
      vi.advanceTimersByTimeAsync(15000).then(() => undefined),
    );
    expect(host.textContent).toContain("Completada");
    expect(host.textContent).not.toContain("No vuelvas a enviar");
    api.mockClear();
    await act(async () =>
      vi.advanceTimersByTimeAsync(15000).then(() => undefined),
    );
    expect(api).not.toHaveBeenCalled();
  });

  it("shows both rejection reasons even if the account catalog is unavailable", async () => {
    api.mockRejectedValueOnce(new Error("offline"));
    history = [
      { ...transfer, status: "rejected", rejection: "balance" },
      { ...transfer, id: "other", status: "rejected", rejection: "provider" },
    ];
    await render();
    expect(host.textContent).toContain("No se pudieron cargar");
    expect(host.textContent).toContain("Saldo insuficiente");
    expect(host.textContent).toContain("proveedor rechazó");
  });
});
