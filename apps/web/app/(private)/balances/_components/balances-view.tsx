"use client";

import { RefreshCw } from "lucide-react";
import { useCallback, useEffect, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Spinner } from "@/components/ui/spinner";
import { getBalances } from "@/lib/balances/get-balances";
import {
  recoveredProviders,
  summarizeBalances,
  type BalanceSnapshot,
  type ProviderBalances,
} from "@/lib/balances/types";
import { balanceTypeLabels, formatMoney } from "@/lib/money";
import { cn } from "@/lib/utils";
import { PageHeading } from "../../_components/page-heading";
import { BalanceSummary } from "./balance-summary";
import { WalletBalances } from "./wallet-balances";

type BalanceState =
  | { status: "loading"; snapshot: null }
  // Integración 3: `recovered` replaces `ceiboRecovered` (any provider, not only Ceibo).
  | {
      status: "ready";
      snapshot: BalanceSnapshot;
      recovered: ProviderBalances[];
    }
  | { status: "refreshing"; snapshot: BalanceSnapshot }
  | { status: "failed"; snapshot: BalanceSnapshot | null };

export function BalancesView({ example }: { example?: BalanceSnapshot }) {
  const [state, setState] = useState<BalanceState>(
    example
      ? { status: "ready", snapshot: example, recovered: [] }
      : {
          status: "loading",
          snapshot: null,
        },
  );
  const pending = useRef<AbortController | null>(null);

  const load = useCallback((snapshot: BalanceSnapshot | null) => {
    const controller = new AbortController();
    pending.current = controller;

    // [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz. Antes se enviaba
    // `snapshot ? "refresh" : "initial"`: el mock devolvía la primera consulta sin Ceibo y la
    // completaba al actualizar (dispara `ceiboRecovered`). Ver lib/balances/get-balances.ts.
    // void getBalances(snapshot ? "refresh" : "initial", controller.signal)
    void getBalances(controller.signal)
      .then(
        (next) => {
          if (!controller.signal.aborted)
            setState({
              status: "ready",
              snapshot: next,
              recovered: recoveredProviders(snapshot, next),
            });
        },
        () => {
          if (!controller.signal.aborted)
            setState({ status: "failed", snapshot });
        },
      )
      .finally(() => {
        if (pending.current === controller) pending.current = null;
      });
  }, []);

  function refresh() {
    if (pending.current) return;

    const { snapshot } = state;
    setState(
      snapshot
        ? { status: "refreshing", snapshot }
        : { status: "loading", snapshot: null },
    );
    load(snapshot);
  }

  useEffect(() => {
    if (example) return;
    load(null);
    return () => {
      pending.current?.abort();
      pending.current = null;
    };
  }, [example, load]);

  const { snapshot } = state;
  const loading = state.status === "loading";
  const refreshing = state.status === "refreshing";
  const failed = state.status === "failed";
  const busy = loading || refreshing;

  const { complete, totals } = summarizeBalances(snapshot);
  const totalsText = totals
    .map(
      (total) =>
        `${formatMoney(total.cents, total.currency)} ${balanceTypeLabels[total.balanceType].toLowerCase()}`,
    )
    .join(", ");
  const announcement = busy
    ? refreshing
      ? "Actualizando saldos."
      : "Consultando saldos."
    : state.status === "ready"
      ? `Consulta ${complete ? "completa" : "parcial"}.${totalsText ? ` Totales: ${totalsText}.` : ""}`
      : "";

  return (
    <>
      <div className="flex min-h-11 items-center justify-between gap-2.5">
        <PageHeading>Saldos</PageHeading>
        <Button
          type="button"
          variant={loading ? "ghost" : "default"}
          aria-disabled={busy}
          onClick={refresh}
          className={cn(
            "h-11 w-28 gap-1.75 rounded-full border-0 px-3 text-[13px] font-semibold md:w-30.75 md:text-sm",
            "aria-disabled:translate-y-0 aria-disabled:cursor-wait motion-reduce:transition-none",
            loading
              ? "w-33 text-sm font-medium text-muted-foreground hover:text-muted-foreground md:w-33"
              : "cursor-pointer",
            refreshing && "w-35 text-sm hover:bg-primary md:w-35",
          )}
        >
          {busy ? (
            <Spinner
              aria-hidden="true"
              className="size-3.5 motion-reduce:animate-none"
            />
          ) : (
            <RefreshCw aria-hidden="true" className="size-3.75" />
          )}
          {loading
            ? "Consultando…"
            : refreshing
              ? "Actualizando…"
              : failed && !snapshot
                ? "Reintentar"
                : "Actualizar"}
        </Button>
      </div>
      <p className="sr-only" role="status">
        {announcement}
      </p>
      <div
        aria-busy={busy}
        className={cn(
          "mt-3.5 grid gap-5 md:mt-5 md:gap-6",
          "lg:grid-cols-[minmax(0,1.23fr)_minmax(0,1fr)] lg:gap-4.5 min-[90rem]:grid-cols-[minmax(0,321fr)_minmax(0,260fr)] min-[90rem]:gap-5.5",
        )}
      >
        <BalanceSummary
          snapshot={snapshot}
          loading={loading}
          refreshing={refreshing}
          failed={failed}
          recovered={state.status === "ready" ? state.recovered : []}
        />
        <WalletBalances snapshot={snapshot} loading={loading} />
      </div>
    </>
  );
}
