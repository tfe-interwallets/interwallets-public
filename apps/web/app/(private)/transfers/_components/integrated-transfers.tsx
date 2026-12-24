"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import {
  refreshTransferData,
  type RefreshResult,
} from "@/lib/transfers/transfer-refresh";
import { Button } from "@/components/ui/button";
import { requestStepUp } from "@/lib/access/step-up";
import { BffError, bffFetch } from "@/lib/bff";
import {
  confirmTransfer,
  readPending,
  reviewTransfer,
} from "@/lib/transfers/transfer-intent";
import type {
  Account,
  Pending,
  Transfer,
  TransferDraft,
  TransferResult,
} from "@/lib/transfers/types";
import { accountName, IntegratedForm } from "./integrated-form";
import {
  transferStates,
  transferGuidance,
  transferFailure,
  type TransferAction,
} from "@/lib/transfers/transfer-feedback";

function money(cents: number, currency: string) {
  return (
    currency +
    " " +
    (cents / 100).toLocaleString("es-AR", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })
  );
}

const storage = "iw.transfer.pending";

export function IntegratedTransfers({ owner }: { owner: string }) {
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [pending, setPending] = useState<Pending | null>(null);
  const [history, setHistory] = useState<Transfer[]>([]);
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);
  const [details, setDetails] = useState<RefreshResult | null>(null);
  const refresh = useRef<AbortController | null>(null);
  const historyVersion = useRef(0);
  const locked = useRef(false);

  useEffect(() => {
    const controller = new AbortController();
    const signal = controller.signal;
    const version = historyVersion.current;
    const saved = readPending(sessionStorage.getItem(storage), owner);
    if (!saved) sessionStorage.removeItem(storage);
    queueMicrotask(() => {
      if (!signal.aborted) setPending(saved);
    });
    bffFetch<Account[]>("transfers/accounts", { signal })
      .then(setAccounts)
      .catch(() => {
        if (!signal.aborted)
          setNotice("No se pudieron cargar las cuentas habilitadas.");
      });
    bffFetch<{ history: Transfer[] }>("transfers", { signal })
      .then((s) => {
        if (version === historyVersion.current && !signal.aborted)
          setHistory(s.history);
      })
      .catch(() => {
        if (!signal.aborted) setNotice("No se pudo actualizar el historial.");
      });
    return () => {
      controller.abort();
      refresh.current?.abort();
    };
  }, [owner]);

  const hasPending = history.some((t) => t.status === "pending");

  useEffect(() => {
    let current: AbortController | undefined;
    async function sync() {
      if (document.hidden || locked.current) return;
      current?.abort();
      const request = new AbortController();
      current = request;
      const version = ++historyVersion.current;
      try {
        const snapshot = await bffFetch<{ history: Transfer[] }>("transfers", {
          signal: request.signal,
        });
        if (
          version !== historyVersion.current ||
          request.signal.aborted ||
          locked.current
        )
          return;
        const resolved = snapshot.history.find(
          (t) =>
            t.status !== "pending" &&
            history.some((h) => h.id === t.id && h.status === "pending"),
        );
        if (resolved) apply({ snapshot, transfer: resolved });
        else setHistory(snapshot.history);
      } catch {
        if (!request.signal.aborted)
          setNotice("No se pudo actualizar el historial. Volvé a consultarlo.");
      }
    }
    const timer = hasPending ? setInterval(sync, 15000) : undefined;
    document.addEventListener("visibilitychange", sync);
    return () => {
      current?.abort();
      clearInterval(timer);
      document.removeEventListener("visibilitychange", sync);
    };
  }, [history, hasPending]);

  function remember(value: Pending | null) {
    if (value) sessionStorage.setItem(storage, JSON.stringify(value));
    else sessionStorage.removeItem(storage);
    setPending(value);
  }

  async function run(step: TransferAction, action: () => Promise<void>) {
    if (locked.current) return;
    locked.current = true;
    setBusy(true);
    setNotice("");
    try {
      await action();
    } catch (error) {
      if (error instanceof BffError && error.status === 403) {
        await requestStepUp("/transfers");
      } else {
        setNotice(transferFailure(step, error));
      }
    } finally {
      locked.current = false;
      setBusy(false);
    }
  }

  function review(draft: TransferDraft, orderId?: string) {
    void run(orderId ? "resume" : "review", async () => {
      const key = crypto.randomUUID();
      const intent = await reviewTransfer(
        {
          account: draft.account,
          destination: draft.destination,
          cents: draft.cents,
        },
        key,
        orderId,
      );
      remember({ owner, key, intent });
    });
  }

  function apply(result: TransferResult) {
    historyVersion.current++;
    setHistory(result.snapshot.history);
    refresh.current?.abort();
    const request = new AbortController();
    refresh.current = request;
    setDetails(null);
    const transfer = result.transfer;
    const message = [
      transferStates[transfer.status],
      money(transfer.cents, transfer.currency),
      transfer.id,
      transferGuidance(transfer),
    ]
      .filter(Boolean)
      .join(" · ");
    setNotice(message);
    void refreshTransferData(result, request.signal)
      .then((read) => {
        if (!request.signal.aborted) setDetails(read);
      })
      .catch(() => {
        if (!request.signal.aborted)
          // Conserva el resultado (y su color) y no pisa un aviso más nuevo.
          setNotice((current) =>
            current === message
              ? message + " · No pudimos actualizar los saldos."
              : current,
          );
      });
  }

  function confirm(saved: Pending) {
    void run("confirm", async () => {
      remember({ ...saved, attempted: true });
      const result = await confirmTransfer(saved.intent, saved.key);
      remember(null);
      apply(result);
    });
  }

  const name = (id: string) => {
    const account = accounts.find((a) => a.id === id);
    return account ? accountName(account) : "Cuenta · " + id.slice(-6);
  };
  const noticeColor = notice.startsWith(transferStates.completed)
    ? "bg-success text-success-foreground"
    : notice.includes("No vuelvas a enviar")
      ? "bg-warning text-warning-foreground"
      : "bg-destructive-surface text-error-text";
  const panel =
    "grid content-start gap-5 rounded-2xl border bg-card p-5 md:p-7";
  return (
    <div className="mx-auto grid w-full max-w-5xl gap-6 px-4 py-6 md:px-8">
      <h1 className="text-3xl font-semibold tracking-tight">Transferencias</h1>
      <p
        role="status"
        className={`rounded-xl px-4 py-3 text-sm break-words empty:hidden ${noticeColor}`}
      >
        {notice}
      </p>
      {details && (
        <aside className="grid gap-2 rounded-xl bg-muted p-4 text-sm">
          <strong>
            Última consulta ·{" "}
            {money(
              details.result.transfer.cents,
              details.result.transfer.currency,
            )}
          </strong>
          {details.partial && (
            <p>
              Información parcial. El resultado de la transferencia se mantiene.
            </p>
          )}
          {details.balances?.providers
            .flatMap((p) => p.accounts)
            .filter((a) =>
              [
                details.result.transfer.account,
                details.result.transfer.destination,
              ].includes(a.accountId),
            )
            .map((a) => (
              <p key={a.accountId}>
                {a.maskedRef} ·{" "}
                {a.balanceType === "AVAILABLE"
                  ? "Disponible"
                  : a.balanceType === "LEDGER"
                    ? "Contable"
                    : "Sin dato"}{" "}
                ·{" "}
                {a.cents === null
                  ? "Sin saldo informado"
                  : money(a.cents, a.currency)}{" "}
                {a.updatedAt && new Date(a.updatedAt).toLocaleString("es-AR")}{" "}
                {a.stale && "· Dato antiguo"}
              </p>
            ))}
          {details.movements && (
            <Link className="underline" href="/movements">
              Ver movimientos actualizados
            </Link>
          )}
        </aside>
      )}
      <div className="grid items-start gap-6 lg:grid-cols-2">
        <section className={panel}>
          <h2 className="text-xl font-semibold">
            {pending ? "Revisá la transferencia" : "Entre mis cuentas"}
          </h2>
          {pending ? (
            <>
              <p>
                Desde {name(pending.intent.account)}
                <br />
                Hacia {name(pending.intent.destination)}
              </p>
              <strong className="text-2xl">
                {money(pending.intent.cents, pending.intent.currency)}
              </strong>
              <p>
                Comisión {money(0, pending.intent.currency)} · Vence a las{" "}
                {new Date(pending.intent.expiresAt).toLocaleTimeString("es-AR")}
              </p>
              <Button disabled={busy} onClick={() => confirm(pending)}>
                {pending.attempted
                  ? "Consultar o reintentar con la misma clave"
                  : "Confirmar transferencia"}
              </Button>
              <Button
                disabled={busy}
                variant="outline"
                onClick={() => remember(null)}
              >
                {pending.attempted ? "Cerrar revisión" : "Cancelar"}
              </Button>
            </>
          ) : accounts.length ? (
            <IntegratedForm accounts={accounts} busy={busy} onReview={review} />
          ) : (
            <Link className="underline" href="/wallets">
              Habilitá transferencias en Billeteras
            </Link>
          )}
        </section>
        <section className={panel}>
          <h2 className="text-xl font-semibold">Historial</h2>
          {!history.length && (
            <p>Todavía no hay transferencias para mostrar.</p>
          )}
          {history.map((t) => (
            <article key={t.id} className="grid gap-2 border-t pt-4">
              <strong>
                {money(t.cents, t.currency)} · {transferStates[t.status]}
              </strong>
              <p className="text-sm">
                {name(t.account)} → {name(t.destination)}
              </p>
              <p className="text-xs text-muted-foreground">
                {new Date(t.occurredAt).toLocaleString("es-AR")}
              </p>
              <code className="text-xs break-all">{t.id}</code>
              {t.status !== "completed" && <p>{transferGuidance(t)}</p>}
              {t.status === "pending" && (
                <>
                  {t.nextAction === "RENEW" && (
                    <Link className="underline" href="/wallets">
                      Renovar permiso en Billeteras
                    </Link>
                  )}
                  {t.nextAction === "RECONFIRM" && (
                    <Button
                      disabled={busy || !!pending}
                      onClick={() => review(t, t.id)}
                    >
                      Revisar para reanudar
                    </Button>
                  )}
                  <Button
                    variant="outline"
                    disabled={busy}
                    onClick={() =>
                      void run("check", async () => {
                        apply(
                          await bffFetch<TransferResult>(
                            "transfers/" + encodeURIComponent(t.id) + "/check",
                            { method: "POST" },
                          ),
                        );
                      })
                    }
                  >
                    Consultar estado
                  </Button>
                </>
              )}
            </article>
          ))}
        </section>
      </div>
    </div>
  );
}
