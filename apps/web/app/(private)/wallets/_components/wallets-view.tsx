"use client";

import { BffError } from "@/lib/bff";
import { requestStepUp, type LinkScope } from "@/lib/access/step-up";

import {
  Check,
  CircleX,
  Link2Off,
  LoaderCircle,
  Plus,
  RotateCw,
  ShieldAlert,
  X,
} from "lucide-react";
import Image from "next/image";
import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Toaster } from "@/components/ui/sonner";
import { cn } from "@/lib/utils";
// [MOCK-DEMO-INACTIVO] Integración 1 — demo catalog and WalletSnapshot of the consent mock:
// import {
//   walletProviders,
//   type WalletOperation,
//   type WalletProvider,
//   // [ESCENARIO-DESACTIVADO] Integración 1 — solo lo usaba la prop `scenario`.
//   // type WalletScenario,
//   type WalletSnapshot,
// } from "@/lib/wallets/demo-wallets";
import { changeWallet, getWallets } from "@/lib/wallets/request-wallets";
import {
  operationFor,
  providerUnavailable,
  visibleProviders,
  type ConsentProvider,
  type WalletOperation,
  type WalletView,
} from "@/lib/wallets/types";
import { PageHeading } from "../../_components/page-heading";
import { WalletCard, WalletCardSkeleton } from "./wallet-card";
import { WalletDialog, type WalletPanel } from "./wallet-dialog";

const compactMedia = "(width < 48rem)";

function subscribeToViewport(update: () => void) {
  const media = window.matchMedia(compactMedia);
  media.addEventListener("change", update);
  return () => media.removeEventListener("change", update);
}

const liveMessages = {
  link: {
    pending: (name: string) => `Vinculando ${name}`,
    pendingDetail: () => "Guardando tu autorización.",
    success: (name: string) => `${name} vinculado`,
    error: (name: string) => `No se pudo vincular ${name}`,
    detail: (count: number) =>
      count === 1 ? "Se agregó 1 cuenta." : `Se agregaron ${count} cuentas.`,
  },
  revoke: {
    pending: () => "Revocando el acceso",
    pendingDetail: (name: string) => `Esperando respuesta de ${name}.`,
    success: (name: string) => `Acceso a ${name} revocado`,
    error: () => "No se pudo revocar el acceso",
    detail: (count: number) =>
      `Retiraste el acceso a ${count === 1 ? "1 cuenta" : `${count} cuentas`}.`,
  },
  // [MOCK-DEMO-INACTIVO] Integración 1 — "reactivate" was replaced by link (revoked) and renew (expired).
  renew: {
    success: (name: string) => `Permiso de ${name} renovado`,
    error: (name: string) => `No se pudo renovar el permiso de ${name}`,
    detail: (count: number) =>
      `Se recuperó el acceso a ${count === 1 ? "1 cuenta" : `${count} cuentas`}.`,
  },
};

const skeletonCount = 2;

export function WalletsView({
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo camino feliz. Props que forzaban escenarios del mock:
  //   scenario: "complete" | "empty" | "partial" | "error" → sin billeteras / Junco sin respuesta / 503.
  //   expanded: boolean (?accounts=all)                    → mostrar todas las cuentas o solo la primera.
  //   failure?: WalletOperation (?fail= / ?demo=)          → la operación fallaba una vez.
  // scenario,
  // expanded,
  // failure,
  example,
}: {
  // scenario: WalletScenario;
  // expanded: boolean;
  // failure?: WalletOperation;
  example?: WalletView;
}) {
  const compact = useSyncExternalStore(
    subscribeToViewport,
    () => window.matchMedia(compactMedia).matches,
    () => false,
  );
  const [snapshot, setSnapshot] = useState<WalletView | null>(example ?? null);
  const [queryFailed, setQueryFailed] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const [panel, setPanel] = useState<WalletPanel>({ kind: "choose" });
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const trigger = useRef<HTMLButtonElement>(null);
  const heading = useRef<HTMLDivElement>(null);
  const mutation = useRef<AbortController>(null);
  // [ESCENARIO-DESACTIVADO] Integración 1 — recordaba que la falla forzada (`failure`) ya ocurrió.
  // const failedOnce = useRef(false);
  const pendingToast = useRef<string | number>(null);

  useEffect(() => {
    if (example) return;
    const controller = new AbortController();
    // [ESCENARIO-DESACTIVADO] Integración 1 — antes:
    // requestWallets({ scenario, expanded, refreshed: attempt > 0, signal: controller.signal })
    // `refreshed` hacía que el mock "recuperara" partial/error. `attempt` sigue disparando el reintento.
    void getWallets(controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return;
        setSnapshot(data);
        setQueryFailed(false);
        setSyncing(false);
      })
      .catch(() => {
        if (controller.signal.aborted) return;
        setQueryFailed(true);
        setSyncing(false);
      });
    return () => controller.abort();
  }, [attempt, example]);

  useEffect(
    () => () => {
      mutation.current?.abort();
      if (pendingToast.current !== null) toast.dismiss(pendingToast.current);
    },
    [],
  );

  const loading = !snapshot && !queryFailed;
  const cards = visibleProviders(snapshot);
  const empty = snapshot !== null && cards.length === 0;

  function show(next: WalletPanel, source: HTMLButtonElement | null) {
    trigger.current = source;
    setPanel(next);
    setOpen(true);
  }

  function retry() {
    setSyncing(true);
    setAttempt((value) => value + 1);
  }

  async function confirm(
    operation: WalletOperation,
    provider: ConsentProvider,
    scope?: LinkScope,
  ) {
    if (mutation.current) return;
    setBusy(true);
    const controller = new AbortController();
    mutation.current = controller;
    const messages = liveMessages[operation];
    const progress =
      operation === "revoke" ? liveMessages.revoke : liveMessages.link;
    const pendingTitle = progress.pending(provider.name);
    const id = toast.loading(pendingTitle, {
      id: `wallet-${provider.id}-${operation}`,
      icon: undefined,
      closeButton: false,
      description: progress.pendingDetail(provider.name),
    });
    pendingToast.current = id;
    setNotice(pendingTitle);
    // [ESCENARIO-DESACTIVADO] Integración 1 — falla forzada una vez por `?fail=` / `?demo=`:
    // const fail = failure === operation && !failedOnce.current;
    // if (fail) failedOnce.current = true;

    try {
      // [ESCENARIO-DESACTIVADO] Integración 1 — antes:
      // const data = await requestWallets({
      //   scenario,
      //   expanded,
      //   refreshed: attempt > 0,
      //   signal: controller.signal,
      //   mutation: { operation, provider: provider.id, fail },
      // });
      const data = await changeWallet(
        provider.id,
        operation,
        controller.signal,
        scope,
      );
      if (controller.signal.aborted) return;
      const count =
        data.providers.find((entry) => entry.id === provider.id)?.accounts
          .length ?? 0;
      setSnapshot(data);
      setQueryFailed(false);
      setOpen(false);
      setNotice(messages.success(provider.name));
      toast.success(messages.success(provider.name), {
        id,
        closeButton: true,
        description: messages.detail(count),
        duration: 4500,
      });
    } catch (error) {
      if (controller.signal.aborted) return;
      if (
        operation !== "revoke" &&
        error instanceof BffError &&
        error.status === 403
      ) {
        toast.dismiss(id);
        await requestStepUp("/wallets");
        return;
      }
      const ErrorIcon = operation === "revoke" ? ShieldAlert : Link2Off;
      const description =
        operation === "revoke"
          ? "El permiso sigue activo. Reintentá."
          : "Volvé a intentarlo.";
      setNotice(`${messages.error(provider.name)}. ${description}`);
      toast.error(messages.error(provider.name), {
        id,
        icon: <ErrorIcon aria-hidden="true" className="size-5" />,
        closeButton: true,
        description,
        duration: 6500,
      });
    } finally {
      if (!controller.signal.aborted) {
        pendingToast.current = null;
        mutation.current = null;
        setBusy(false);
      }
    }
  }

  const linkButton = (
    <Button
      type="button"
      data-guide-target="link"
      aria-haspopup="dialog"
      className="h-11 cursor-pointer gap-1.5 rounded-full border-0 px-3.5 text-[13px]/[17px] font-semibold md:text-sm/4.5"
      onClick={(event) => show({ kind: "choose" }, event.currentTarget)}
    >
      <Plus aria-hidden="true" className="size-[15px]" />
      Vincular
    </Button>
  );

  return (
    <div className="-mt-1.5 flex flex-col gap-3.5 md:mt-0 md:gap-6 lg:-mt-[5px] min-[90rem]:-mt-2">
      <div
        ref={heading}
        tabIndex={-1}
        className={cn(
          "flex items-center justify-between gap-2.5 outline-none",
          !empty && "min-h-11",
        )}
      >
        <PageHeading>Billeteras</PageHeading>
        {loading ? (
          <p
            role="status"
            className="flex min-h-11 items-center gap-2 text-[13px]/[17px] text-muted-foreground"
          >
            <LoaderCircle
              aria-hidden="true"
              className="size-4 animate-spin motion-reduce:animate-none"
            />
            Consultando
          </p>
        ) : (
          !empty && linkButton
        )}
      </div>
      <p role="status" className="sr-only">
        {notice}
      </p>
      {queryFailed && (
        <div className="grid grid-cols-[auto_minmax(0,1fr)] items-start gap-x-2.5 gap-y-2 rounded-[11px] bg-destructive-surface p-3 text-error-text md:grid-cols-[auto_minmax(0,1fr)_auto] md:items-center md:p-4">
          <span className="row-span-2 grid size-[58px] place-items-center rounded-[10px] bg-white/40 md:row-span-1 md:size-[41px]">
            <CircleX aria-hidden="true" className="size-7.5 md:size-6" />
          </span>
          <div role="status" className="min-w-0">
            <p className="text-[15px]/[19px] font-bold">
              No pudimos cargar tus billeteras
            </p>
            <p className="mt-[5px] text-[13px]/[17px] font-medium text-[#85413c]">
              Volvé a intentar la consulta.
            </p>
          </div>
          <Button
            type="button"
            variant="ghost"
            disabled={syncing}
            className="col-start-2 h-11 w-[110px] cursor-pointer rounded-full border-none bg-[#e9c2ba] px-3 text-[13px] font-semibold text-[#6e2e29] hover:bg-[#e1afa4] md:col-start-3 md:h-10"
            onClick={retry}
          >
            <RotateCw
              aria-hidden="true"
              className={cn(
                "size-3.5",
                syncing && "animate-spin motion-reduce:animate-none",
              )}
            />
            {syncing ? "Consultando" : "Reintentar"}
          </Button>
        </div>
      )}
      {empty ? (
        <section
          aria-label="Sin billeteras"
          className="flex min-h-[390px] flex-col items-center justify-center gap-6.5 px-4 py-9 text-center md:min-h-[382px]"
        >
          <Image
            src="/illustrations/03-wallet.svg"
            alt=""
            width={148}
            height={148}
            className="size-37 object-contain"
          />
          <div className="flex flex-col items-center gap-3.5">
            <h2 className="max-w-[18rem] text-[19px]/[25px] font-semibold md:max-w-none md:text-[23px]/[30px]">
              Todavía no tenés billeteras vinculadas
            </h2>
            <p className="text-sm/4.5 text-muted-foreground">
              Vinculá una para ver tus saldos y movimientos.
            </p>
            {linkButton}
          </div>
        </section>
      ) : (
        (loading || snapshot) && (
          <section
            aria-label="Proveedores vinculados"
            aria-busy={loading}
            className="grid items-start gap-2 md:gap-3.5 lg:grid-cols-3"
          >
            {loading &&
              Array.from({ length: skeletonCount }, (_, index) => (
                <WalletCardSkeleton key={index} />
              ))}
            {snapshot &&
              cards.map((provider) => (
                <WalletCard
                  key={provider.id}
                  provider={provider}
                  view={snapshot}
                  unavailable={providerUnavailable(snapshot, provider.id)}
                  syncing={syncing}
                  compact={compact}
                  onOptions={(source) =>
                    show({ kind: "options", provider }, source)
                  }
                  onRevoke={(source) =>
                    show({ kind: "revoke", provider }, source)
                  }
                  onRelink={(source) =>
                    show(
                      { kind: operationFor(provider.status), provider },
                      source,
                    )
                  }
                  onRetry={retry}
                />
              ))}
          </section>
        )
      )}
      <WalletDialog
        compact={compact}
        panel={panel}
        snapshot={snapshot}
        open={open}
        busy={busy}
        onClose={() => setOpen(false)}
        onChange={setPanel}
        onConfirm={confirm}
        finalFocus={() =>
          trigger.current?.isConnected ? trigger.current : heading.current
        }
      />
      {!example && (
        <Toaster
          richColors
          position={compact ? "top-right" : "bottom-right"}
          className="min-[601px]:w-90!"
          offset={24}
          mobileOffset={16}
          closeButton
          containerAriaLabel="Avisos de Billeteras"
          icons={{
            loading: (
              <LoaderCircle
                aria-hidden="true"
                className="size-5 animate-spin motion-reduce:animate-none"
              />
            ),
            success: <Check aria-hidden="true" className="size-4" />,
            error: <X aria-hidden="true" className="size-4" />,
            close: <X aria-hidden="true" className="size-4" />,
          }}
          toastOptions={{
            unstyled: true,
            closeButtonAriaLabel: "Cerrar aviso",
            classNames: {
              toast:
                "group/toast flex min-h-20 w-full items-center gap-2.5 rounded-[12px] bg-muted px-3 py-2.5 font-sans text-[#33312b] shadow-floating-panel data-[type=error]:bg-destructive-surface data-[type=error]:text-error-text data-[type=success]:bg-success data-[type=success]:text-success-foreground",
              icon: "relative grid size-8 shrink-0 place-items-center rounded-full bg-[#33312b] text-white group-data-[type=error]/toast:bg-destructive group-data-[type=success]/toast:bg-success-foreground",
              content: "flex min-w-0 flex-1 flex-col gap-1",
              title: "text-base/5 font-semibold",
              description: "text-sm/5",
              closeButton:
                "order-last grid size-11 shrink-0 cursor-pointer place-items-center rounded-full hover:bg-black/5 focus-visible:outline-2 focus-visible:outline-ring",
            },
          }}
        />
      )}
    </div>
  );
}
