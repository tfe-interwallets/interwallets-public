"use client";

import {
  ArrowUpRight,
  Check,
  Clock3,
  History,
  LoaderCircle,
  OctagonX,
  RotateCw,
  X,
} from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Toaster } from "@/components/ui/sonner";
import { formatBalance } from "@/lib/balances/demo-balances";
import {
  movementAccount,
  movementWallets,
  type MovementAccountId,
} from "@/lib/movements/demo-movements";
import {
  type OwnTransfer,
  type TransferDraft,
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo lo usaba la prop `scenario`.
  // type TransferScenario,
  type TransferSnapshot,
} from "@/lib/transfers/demo-transfers";
import {
  checkTransfer,
  getTransfers,
  sendTransfer,
} from "@/lib/transfers/request-transfers";
import { PageHeading } from "../../_components/page-heading";
import { MovementDetail } from "../../movements/_components/movement-detail";
import { useCompactMovements } from "../../movements/_components/use-compact-movements";
import { TransferConfirmation, TransferForm } from "./transfer-form";
import { TransferHistory } from "./transfer-history";

type Tab = "new" | "history";

const tabStyle =
  "h-[38px]! cursor-pointer rounded-full border-0 px-3.5 text-[12px] font-semibold text-[#55400b] hover:bg-accent data-active:bg-primary! data-active:text-foreground data-active:shadow-none! [&:after]:hidden max-[350px]:px-2 max-[350px]:text-[11px] motion-reduce:transition-none";

function transferDestination(record: OwnTransfer) {
  return (
    movementAccount(record.destination)?.wallet.name ??
    "La billetera de destino"
  );
}

function outcomeMessage(record: OwnTransfer) {
  const name = transferDestination(record);
  const destination = movementAccount(record.destination)?.account.name;
  const source =
    movementAccount(record.account)?.wallet.name ?? "la billetera de origen";
  switch (record.status) {
    case "completed":
      return {
        title: "Transferencia completada",
        description: `${name} acreditó ${formatBalance(record.cents)}.`,
        detail: `${name} confirmó la acreditación en tu cuenta ${destination}.`,
      };
    case "rejected":
      return {
        title: "Transferencia rechazada",
        description:
          record.rejection === "balance"
            ? "Saldo insuficiente en el origen."
            : "La billetera informó el rechazo.",
        detail:
          record.rejection === "balance"
            ? `Al confirmar, el saldo de ${source} era insuficiente. No se debitó el importe.`
            : "La billetera informó el rechazo. El importe no se debitó.",
      };
    case "pending":
      return {
        title: "Pendiente de verificación",
        description: `Registrada. ${name} sin confirmar.`,
        detail: `${name} todavía no confirmó la recepción. Podés consultar el estado con la misma referencia.`,
      };
  }
}

export function TransfersView({
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz. Props que forzaban escenarios del mock:
  //   scenario: "complete" | "empty" | "single"  → historial vacío / una sola cuenta.
  //   outcome: OwnTransfer["status"]             → resultado elegido al enviar (?result=).
  //   verification: OwnTransfer["status"]        → resolución elegida al consultar estado (?verification=).
  // scenario,
  initialTab,
  // outcome,
  // verification,
  example,
}: {
  // scenario: TransferScenario;
  initialTab: Tab;
  // outcome: OwnTransfer["status"];
  // verification: OwnTransfer["status"];
  example?: TransferSnapshot;
}) {
  const compact = useCompactMovements();
  const [tab, setTab] = useState<Tab>(initialTab);
  const [snapshot, setSnapshot] = useState<TransferSnapshot | null>(
    example ?? null,
  );
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadAttempt, setLoadAttempt] = useState(0);
  const [origin, setOrigin] = useState<MovementAccountId>();
  const [destination, setDestination] = useState<MovementAccountId>();
  const [amount, setAmount] = useState("");
  const [draft, setDraft] = useState<TransferDraft>();
  const [confirming, setConfirming] = useState(false);
  const [sending, setSending] = useState(false);
  const [checking, setChecking] = useState(false);
  const [activeId, setActiveId] = useState<string>();
  const [detailOpen, setDetailOpen] = useState(false);
  const [historyVersion, setHistoryVersion] = useState(0);
  const [notice, setNotice] = useState("");
  const [stillPending, setStillPending] = useState<string>();
  const historyHeading = useRef<HTMLHeadingElement>(null);
  const newTab = useRef<HTMLButtonElement>(null);
  const confirmTrigger = useRef<HTMLButtonElement>(null);
  const detailTrigger = useRef<HTMLButtonElement>(null);
  const queuedDetail = useRef<string>(null);
  const command = useRef<AbortController>(null);
  const attempt = useRef<{ key: string; token: string }>(null);
  const toastId = useRef<string | number>(null);
  const active = snapshot?.history.find(({ id }) => id === activeId);

  useEffect(() => {
    if (example) return;
    const controller = new AbortController();
    // [ESCENARIO-DESACTIVADO] antes: getTransfers(scenario, controller.signal)
    void getTransfers(controller.signal).then(
      (data) => {
        if (!controller.signal.aborted) setSnapshot(data);
      },
      () => {
        if (!controller.signal.aborted) setLoadFailed(true);
      },
    );
    return () => controller.abort();
  }, [example, loadAttempt]);

  useEffect(
    () => () => {
      command.current?.abort();
      if (toastId.current !== null) toast.dismiss(toastId.current);
    },
    [],
  );

  function showNew() {
    setTab("new");
    requestAnimationFrame(() => newTab.current?.focus());
  }

  function review(next: TransferDraft, trigger: HTMLButtonElement | null) {
    confirmTrigger.current = trigger;
    setDraft(next);
    setConfirming(true);
  }

  async function send() {
    if (!draft || command.current) return;
    const key = JSON.stringify(draft);
    if (attempt.current?.key !== key)
      attempt.current = { key, token: crypto.randomUUID() };
    const controller = new AbortController();
    command.current = controller;
    setSending(true);
    setNotice("Enviando transferencia");
    const id = toast.loading("Enviando transferencia", {
      description: "Esperando a los proveedores.",
      closeButton: false,
    });
    toastId.current = id;
    try {
      // [ESCENARIO-DESACTIVADO] Integración 1 — antes el cliente elegía el resultado con `outcome`:
      // const result = await changeTransfer(scenario, controller.signal, {
      //   kind: "send",
      //   draft,
      //   token: attempt.current.token,
      //   outcome,
      // });
      // El token viaja ahora como header `Idempotency-Key` (mismo token = misma orden al reintentar).
      const result = await sendTransfer(
        draft,
        attempt.current.token,
        controller.signal,
      );
      if (controller.signal.aborted) return;
      attempt.current = null;
      queuedDetail.current = result.transfer.id;
      detailTrigger.current = null;
      setSnapshot(result.snapshot);
      setHistoryVersion((version) => version + 1);
      setTab("history");
      setConfirming(false);
      setOrigin(undefined);
      setDestination(undefined);
      setAmount("");
      const { title, description } = outcomeMessage(result.transfer);
      const show =
        result.transfer.status === "completed"
          ? toast.success
          : result.transfer.status === "rejected"
            ? toast.error
            : toast.warning;
      toast.dismiss(id);
      const finalToast = show(title, {
        description,
        duration: 5500,
        closeButton: true,
        position: compact ? "top-right" : "bottom-left",
      });
      toastId.current = finalToast;
      setNotice(`${title}. ${description}`);
    } catch {
      if (controller.signal.aborted) return;
      const title = "No se pudo confirmar el envío";
      setNotice(title);
      toast.error(title, {
        id,
        description: "Reintentá para consultar la misma orden.",
        closeButton: true,
        duration: 6500,
      });
    } finally {
      if (!controller.signal.aborted) {
        command.current = null;
        setSending(false);
      }
    }
  }

  async function checkStatus() {
    if (active?.status !== "pending" || command.current) return;
    const controller = new AbortController();
    command.current = controller;
    setChecking(true);
    setNotice("Consultando estado");
    try {
      // [ESCENARIO-DESACTIVADO] Integración 1 — antes el cliente elegía la resolución con `verification`:
      // const result = await changeTransfer(scenario, controller.signal, {
      //   kind: "check",
      //   id: active.id,
      //   outcome: verification,
      // });
      // Ahora el backend resuelve la pendiente como completed; `stillPending` queda para la prueba futura.
      const result = await checkTransfer(active.id, controller.signal);
      if (controller.signal.aborted) return;
      setSnapshot(result.snapshot);
      const remains = result.transfer.status === "pending";
      setStillPending(remains ? active.id : undefined);
      setNotice(
        remains
          ? "La transferencia sigue pendiente de verificación."
          : outcomeMessage(result.transfer).title,
      );
    } catch {
      if (controller.signal.aborted) return;
      setNotice("No se pudo consultar el estado");
      toastId.current = toast.error("No se pudo consultar el estado", {
        description: "Volvé a intentarlo.",
      });
    } finally {
      if (!controller.signal.aborted) {
        setChecking(false);
        command.current = null;
      }
    }
  }

  function closeConfirmation() {
    if (queuedDetail.current) {
      setActiveId(queuedDetail.current);
      setDetailOpen(true);
      queuedDetail.current = null;
    }
    setDraft(undefined);
  }

  return (
    <>
      <Tabs
        value={tab}
        onValueChange={(value) => setTab(value as Tab)}
        className="-mt-1.5 gap-3.5 md:mt-0 md:gap-6 lg:-mt-[5px] min-[90rem]:-mt-2"
      >
        <header className="flex flex-col gap-[7px] md:flex-row md:items-center md:justify-between md:gap-2.5">
          <div className="flex min-w-0 flex-col gap-1">
            <PageHeading>Transferencias</PageHeading>
            <p className="hidden text-[14px]/[19px] text-muted-foreground md:block">
              Entre tus cuentas en pesos argentinos.
            </p>
          </div>
          <TabsList
            aria-label="Transferencias"
            className="h-[46px]! w-full shrink-0 justify-stretch gap-[3px] rounded-full bg-warning p-1 md:w-72"
          >
            <TabsTrigger
              ref={newTab}
              value="new"
              className={`${tabStyle} md:w-44 md:flex-none`}
            >
              <ArrowUpRight aria-hidden="true" className="size-4" /> Nueva
              transferencia
            </TabsTrigger>
            <TabsTrigger
              value="history"
              className={`${tabStyle} font-medium data-active:font-semibold`}
            >
              <History aria-hidden="true" className="size-4" /> Historial
            </TabsTrigger>
          </TabsList>
        </header>
        {loadFailed && (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-[11px] bg-destructive-surface p-4 text-error-text">
            <p role="status" className="text-sm font-semibold">
              No pudimos cargar tus transferencias
            </p>
            <Button
              type="button"
              variant="ghost"
              className="h-10 cursor-pointer rounded-full bg-black/5"
              onClick={() => {
                setLoadFailed(false);
                setLoadAttempt((current) => current + 1);
              }}
            >
              <RotateCw aria-hidden="true" className="size-3.5" /> Reintentar
            </Button>
          </div>
        )}
        <TabsContent value="new">
          <TransferForm
            snapshot={snapshot}
            origin={origin}
            destination={destination}
            amount={amount}
            onOrigin={(id) => {
              setOrigin(id);
              if (destination === id) setDestination(undefined);
            }}
            onDestination={setDestination}
            onAmount={setAmount}
            onReview={review}
            busy={sending || checking}
          />
        </TabsContent>
        <TabsContent value="history">
          {snapshot ? (
            <TransferHistory
              key={historyVersion}
              history={snapshot.history}
              heading={historyHeading}
              onNew={showNew}
              onDetail={(record, trigger) => {
                detailTrigger.current = trigger;
                setActiveId(record.id);
                setDetailOpen(true);
              }}
            />
          ) : (
            !loadFailed && (
              <p
                role="status"
                className="flex items-center gap-2 rounded-[18px] bg-card p-6 text-sm text-muted-foreground"
              >
                <LoaderCircle
                  aria-hidden="true"
                  className="size-4 motion-safe:animate-spin"
                />{" "}
                Consultando transferencias
              </p>
            )
          )}
        </TabsContent>
      </Tabs>
      <p role="status" className="sr-only">
        {notice}
      </p>
      {draft && (
        <TransferConfirmation
          draft={draft}
          open={confirming}
          sending={sending}
          onBack={() => setConfirming(false)}
          onConfirm={send}
          onClosed={closeConfirmation}
          finalFocus={() =>
            confirmTrigger.current?.isConnected
              ? confirmTrigger.current
              : historyHeading.current
          }
        />
      )}
      {active && (
        <MovementDetail
          movement={active}
          catalog={movementWallets}
          showAccount
          open={detailOpen}
          onOpenChange={setDetailOpen}
          finalFocus={() =>
            detailTrigger.current?.getClientRects().length
              ? detailTrigger.current
              : historyHeading.current
          }
          ownTransfer={{
            note:
              active.status === "pending" && active.id === stillPending
                ? `${transferDestination(active)} todavía no confirmó la acreditación. Podés volver a consultar más tarde.`
                : outcomeMessage(active).detail,
            checking,
            onCheck: checkStatus,
          }}
        />
      )}
      {!example && (
        <Toaster
          richColors
          closeButton
          position={compact ? "top-right" : "bottom-right"}
          offset={24}
          mobileOffset={16}
          containerAriaLabel="Avisos de Transferencias"
          className="TransfersToasts"
          icons={{
            loading: (
              <LoaderCircle
                aria-hidden="true"
                className="size-5 motion-safe:animate-spin"
              />
            ),
            success: <Check aria-hidden="true" className="size-5" />,
            warning: <Clock3 aria-hidden="true" className="size-5" />,
            error: <OctagonX aria-hidden="true" className="size-5" />,
            close: <X aria-hidden="true" className="size-4" />,
          }}
          toastOptions={{
            unstyled: true,
            closeButtonAriaLabel: "Cerrar aviso",
            classNames: {
              toast:
                "group/toast flex min-h-20 w-full items-center gap-2.5 rounded-xl bg-muted px-3 py-2.5 text-foreground shadow-floating-panel data-[type=error]:bg-destructive-surface data-[type=error]:text-error-text data-[type=success]:bg-success data-[type=success]:text-success-foreground data-[type=warning]:bg-warning data-[type=warning]:text-warning-foreground",
              icon: "relative grid size-8 shrink-0 place-items-center rounded-full bg-[#33312b] text-white group-data-[type=error]/toast:bg-destructive group-data-[type=success]/toast:bg-success-foreground group-data-[type=warning]/toast:bg-[#805a14]",
              content: "flex min-w-0 flex-1 flex-col gap-1",
              title: "text-base/5 font-semibold",
              description: "text-sm/5",
              closeButton:
                "order-last grid size-11 shrink-0 cursor-pointer place-items-center rounded-full hover:bg-black/5 focus-visible:outline-2 focus-visible:outline-ring",
            },
          }}
        />
      )}
    </>
  );
}
