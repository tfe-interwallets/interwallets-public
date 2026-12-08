"use client";

import Image from "next/image";
import { AlertCircle, Link2, RefreshCw } from "lucide-react";
import { useCallback, useEffect, useRef, useState } from "react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { PageHeading } from "../../_components/page-heading";
import { Spinner } from "@/components/ui/spinner";
import {
  type ProviderId,
  type WalletAccount,
  type WalletOperation,
  type WalletsScenario,
  type WalletsSnapshot,
} from "../types";
import { getWallets, runWalletOperation } from "../service";
import { WalletsActionDialog } from "./wallets-action-dialog";
import type {
  OperationState,
  WalletsModalState,
} from "./wallets-action-dialog";
import { WalletCard } from "./wallet-card";

type LoadState =
  | { status: "loading"; snapshot: null }
  | { status: "ready"; snapshot: WalletsSnapshot }
  | { status: "failed"; snapshot: WalletsSnapshot | null };

function scenarioFromLocation(): WalletsScenario {
  const value = new URLSearchParams(window.location.search).get("demo");
  const scenarios: WalletsScenario[] = [
    "empty",
    "partial",
    "error",
    "link-error",
    "revoke-error",
    "reauthorize-error",
  ];
  return scenarios.includes(value as WalletsScenario)
    ? (value as WalletsScenario)
    : "default";
}

export function WalletsView() {
  const scenario = useRef<WalletsScenario>("default");
  const [state, setState] = useState<LoadState>({
    status: "loading",
    snapshot: null,
  });
  const [modal, setModal] = useState<WalletsModalState>({ kind: "closed" });
  const [operationState, setOperationState] = useState<OperationState>("idle");
  const [operationMessage, setOperationMessage] = useState("");
  const [operationBusy, setOperationBusy] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const pending = useRef<AbortController | null>(null);
  const operationPending = useRef(false);

  const load = useCallback(
    (nextScenario: WalletsScenario, preserve = false) => {
      pending.current?.abort();
      const controller = new AbortController();
      pending.current = controller;
      if (!preserve) setState({ status: "loading", snapshot: null });

      void getWallets(nextScenario, controller.signal)
        .then(
          (snapshot) => {
            if (!controller.signal.aborted) {
              setState({ status: "ready", snapshot });
              setRefreshing(false);
            }
          },
          () => {
            if (!controller.signal.aborted) {
              setState((current) => ({
                status: "failed",
                snapshot: preserve ? current.snapshot : null,
              }));
              setRefreshing(false);
            }
          },
        )
        .finally(() => {
          if (pending.current === controller) pending.current = null;
        });
    },
    [],
  );

  useEffect(() => {
    const controller = new AbortController();
    pending.current = controller;
    const initialScenario = scenarioFromLocation();
    scenario.current = initialScenario;
    void getWallets(initialScenario, controller.signal)
      .then(
        (snapshot) => {
          if (!controller.signal.aborted) {
            setState({ status: "ready", snapshot });
          }
        },
        () => {
          if (!controller.signal.aborted) {
            setState({ status: "failed", snapshot: null });
          }
        },
      )
      .finally(() => {
        if (pending.current === controller) pending.current = null;
      });
    return () => {
      pending.current?.abort();
      pending.current = null;
    };
  }, []);

  const snapshot = state.snapshot;
  const accounts = snapshot?.accounts ?? [];
  const busy = state.status === "loading" || refreshing;

  function refresh() {
    if (pending.current || refreshing) return;
    setRefreshing(true);
    load(state.status === "failed" ? "default" : scenario.current, true);
  }

  async function perform(
    operation: WalletOperation,
    accountId: string | ProviderId,
  ) {
    if (operationPending.current) return;
    operationPending.current = true;
    setOperationBusy(true);
    setOperationState("pending");
    setOperationMessage(
      operation === "link"
        ? "Vinculando la billetera…"
        : operation === "revoke"
          ? "Revocando el acceso…"
          : "Renovando el acceso…",
    );
    const controller = new AbortController();
    try {
      const operationScenario = scenario.current;
      await runWalletOperation(
        operation,
        accountId,
        operationScenario,
        controller.signal,
      );
      const resultScenario =
        operation === "link" && operationScenario === "empty"
          ? "default"
          : operationScenario;
      scenario.current = resultScenario;
      const refreshed = await getWallets(resultScenario, controller.signal);
      setState({ status: "ready", snapshot: refreshed });
      setOperationState("success");
      setOperationMessage(
        operation === "link"
          ? "La billetera quedó vinculada."
          : operation === "revoke"
            ? "El acceso se revocó correctamente."
            : "La billetera quedó vinculada de nuevo.",
      );
    } catch {
      setOperationState("error");
      setOperationMessage(
        "No pudimos completar la acción. Tu información de demostración sigue igual; podés intentar de nuevo.",
      );
    } finally {
      operationPending.current = false;
      setOperationBusy(false);
    }
  }

  function openLink() {
    setOperationState("idle");
    setOperationMessage("");
    setModal({ kind: "link", provider: null, consent: false });
  }

  function openOperation(
    operation: "revoke" | "reauthorize",
    account: WalletAccount,
  ) {
    setOperationState("idle");
    setOperationMessage("");
    setModal({ kind: "operation", operation, account });
  }

  function closeModal() {
    if (operationPending.current) return;
    setModal({ kind: "closed" });
    setOperationState("idle");
  }

  const usedProviders = new Set(accounts.map((account) => account.provider));

  return (
    <>
      <div className="flex min-h-11 items-center justify-between gap-3">
        <PageHeading>Billeteras</PageHeading>
        <Button
          type="button"
          onClick={openLink}
          className="h-10 gap-1.5 rounded-full px-4"
        >
          <Link2 aria-hidden="true" className="size-4" />
          Vincular
        </Button>
      </div>

      <p role="status" aria-live="polite" className="sr-only">
        {busy ? "Consultando billeteras." : ""}
      </p>

      <section
        aria-label="Billeteras vinculadas"
        aria-busy={busy}
        className="mt-4 md:mt-5"
      >
        {snapshot?.partial && (
          <Alert className="mb-4 border-warning-foreground/20 bg-warning/60">
            <AlertCircle aria-hidden="true" />
            <AlertTitle>Consulta parcial</AlertTitle>
            <AlertDescription>
              Algunas conexiones no respondieron. Las billeteras disponibles se
              muestran abajo.
            </AlertDescription>
          </Alert>
        )}

        {state.status === "failed" && (
          <Alert variant="destructive" className="mb-4">
            <AlertCircle aria-hidden="true" />
            <AlertTitle>No pudimos cargar tus billeteras</AlertTitle>
            <AlertDescription>
              Revisá tu conexión e intentá de nuevo. No se modificó ninguna
              vinculación.
            </AlertDescription>
            <div className="mt-3">
              <Button variant="outline" onClick={refresh} disabled={refreshing}>
                {refreshing ? (
                  <Spinner aria-hidden="true" />
                ) : (
                  <RefreshCw aria-hidden="true" />
                )}
                Reintentar
              </Button>
            </div>
          </Alert>
        )}

        {state.status === "loading" && (
          <div
            className="grid gap-3.5 sm:grid-cols-2 xl:grid-cols-3"
            aria-label="Cargando"
          >
            {Array.from({ length: 3 }, (_, index) => (
              <div
                key={index}
                className="h-40 animate-pulse rounded-2xl bg-card shadow-floating-panel motion-reduce:animate-none"
              />
            ))}
          </div>
        )}

        {state.status === "ready" && accounts.length > 0 && (
          <div className="grid gap-3.5 sm:grid-cols-2 xl:grid-cols-3">
            {accounts.map((account) => (
              <WalletCard
                key={account.id}
                account={account}
                busy={busy || operationBusy}
                onAction={openOperation}
              />
            ))}
          </div>
        )}

        {state.status === "ready" && accounts.length === 0 && (
          <div className="flex min-h-[24rem] flex-col items-center justify-center px-5 py-10 text-center">
            <Image
              src="/illustrations/03-wallet.svg"
              alt=""
              width={112}
              height={112}
              className="mb-5"
            />
            <h2 className="font-heading text-base font-semibold">
              Todavía no tenés billeteras vinculadas
            </h2>
            <p className="mt-1 max-w-sm text-sm text-muted-foreground">
              Vinculá una para ver tus saldos y movimientos.
            </p>
            <Button onClick={openLink} className="mt-4 rounded-full px-4">
              <Link2 aria-hidden="true" />
              Vincular
            </Button>
          </div>
        )}

        {state.status === "ready" && accounts.length > 0 && (
          <div className="mt-4 flex justify-end">
            <Button
              variant="ghost"
              onClick={refresh}
              disabled={busy}
              className="rounded-full text-muted-foreground"
            >
              {busy ? (
                <Spinner aria-hidden="true" />
              ) : (
                <RefreshCw aria-hidden="true" />
              )}
              {busy ? "Actualizando…" : "Actualizar"}
            </Button>
          </div>
        )}
      </section>

      <WalletsActionDialog
        modal={modal}
        setModal={setModal}
        usedProviders={usedProviders}
        operationBusy={operationBusy}
        operationState={operationState}
        operationMessage={operationMessage}
        onPerform={perform}
        onDismiss={closeModal}
      />
    </>
  );
}
