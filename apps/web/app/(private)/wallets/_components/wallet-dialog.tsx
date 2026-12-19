import {
  ArrowLeft,
  ChevronRight,
  CircleX,
  ShieldCheck,
  ShieldX,
} from "lucide-react";
import { useEffect, useRef } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Drawer,
  DrawerContent,
  DrawerDescription,
  DrawerTitle,
} from "@/components/ui/drawer";
// [MOCK-DEMO-INACTIVO] Integración 1 — demo catalog and WalletSnapshot of the consent mock:
// import {
//   walletProviders,
//   type WalletOperation,
//   type WalletProvider,
//   type WalletSnapshot,
// } from "@/lib/wallets/demo-wallets";
import { formatInstant } from "@/lib/balances/types";
import { lastFour } from "@/lib/providers/account-catalog";
import {
  operationFor,
  type ConsentProvider,
  type WalletOperation,
  type WalletView,
} from "@/lib/wallets/types";
import { WalletAvatar, walletRevokeAction } from "./wallet-card";

export type WalletPanel =
  | { kind: "choose" }
  | { kind: "options"; provider: ConsentProvider }
  | {
      kind: WalletOperation;
      provider: ConsentProvider;
      fromChooser?: boolean;
    };

const overlay =
  "bg-[#15151548] supports-backdrop-filter:backdrop-blur-none motion-reduce:transition-none motion-reduce:animate-none";
const action = "h-11 cursor-pointer gap-1.5 rounded-full border-0 px-3";

export function WalletDialog({
  compact,
  panel,
  open,
  busy,
  snapshot,
  onClose,
  onChange,
  onConfirm,
  finalFocus,
  preview = false,
}: {
  compact: boolean;
  panel: WalletPanel;
  open: boolean;
  busy: boolean;
  snapshot: WalletView | null;
  onClose: () => void;
  onChange: (panel: WalletPanel) => void;
  onConfirm: (
    operation: WalletOperation,
    provider: ConsentProvider,
    scope?: "READ" | "TRANSFER",
  ) => void;
  finalFocus: () => HTMLElement | null;
  preview?: boolean;
}) {
  const transfer = useRef<HTMLInputElement>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  const Title = preview ? "h2" : compact ? DrawerTitle : DialogTitle;
  const Description = preview
    ? "p"
    : compact
      ? DrawerDescription
      : DialogDescription;
  const chooser = panel.kind === "choose";
  const options = panel.kind === "options";
  const revoking = panel.kind === "revoke";
  const renewing = panel.kind === "renew";
  const providers = snapshot?.providers ?? [];

  useEffect(() => {
    if (open && !preview) heading.current?.focus({ preventScroll: true });
  }, [open, panel, preview]);

  function changeOpen(next: boolean) {
    if (!next && !busy) onClose();
  }

  function selectProvider(selected: ConsentProvider) {
    // [MOCK-DEMO-INACTIVO] antes: revocado → "reactivate". Ahora revocado → link (vincular de nuevo), vencido → renew.
    onChange({
      kind: operationFor(selected.status),
      provider: selected,
      fromChooser: true,
    });
  }

  const title = chooser
    ? "Elegí un proveedor"
    : options
      ? panel.provider.name
      : revoking
        ? `¿Revocar el acceso a ${panel.provider.name}?`
        : renewing
          ? "Renovar el permiso"
          : "Autorizar a Interwallets";
  const allLinked =
    providers.length > 0 &&
    providers.every(({ status }) => status === "linked");
  const description = chooser
    ? allLinked
      ? "Todos los proveedores de prueba ya están vinculados."
      : "Seleccioná la billetera que querés vincular."
    : revoking
      ? "Para volver a acceder a tus cuentas, Interwallets necesitará una nueva autorización."
      : options
        ? panel.provider.expiresAt
          ? `Permiso hasta ${formatInstant(panel.provider.expiresAt)}.`
          : undefined
        : `${panel.provider.name} compartirá los datos de tus cuentas con Interwallets si das tu permiso.`;
  const back = !chooser && !options && !revoking && panel.fromChooser;

  const contents = (
    <div className="flex min-h-0 flex-col gap-4 overflow-y-auto overscroll-contain px-5 pb-[max(1.25rem,env(safe-area-inset-bottom))] md:px-6 md:pb-6">
      <header className="flex flex-col gap-1.5">
        <Title
          ref={heading}
          tabIndex={-1}
          className={
            options
              ? "text-[22px]/[29px] font-semibold outline-none"
              : "text-[23px]/[30px] font-semibold tracking-[-0.65px] outline-none"
          }
        >
          {title}
        </Title>
        {description && (
          <Description className="text-sm/4.5 text-pretty">
            {description}
          </Description>
        )}
      </header>
      {chooser && (
        <ul className="grid gap-1.5">
          {providers.map((wallet) => {
            const linked = wallet.status === "linked";
            return (
              <li key={wallet.id}>
                <Button
                  type="button"
                  variant="ghost"
                  disabled={linked}
                  onClick={() => selectProvider(wallet)}
                  className="h-14 w-full cursor-pointer justify-start gap-3 rounded-[12px] border-0 bg-muted px-3 text-[15px]/[19px] font-semibold hover:bg-secondary disabled:opacity-100"
                >
                  <WalletAvatar provider={wallet} />
                  <span className="flex-1 text-left">{wallet.name}</span>
                  {linked || wallet.status === "expired" ? (
                    <span className="text-xs font-medium text-muted-foreground">
                      {linked ? "Vinculado" : "Vencido"}
                    </span>
                  ) : (
                    <ChevronRight
                      aria-hidden="true"
                      className="size-4 text-muted-foreground"
                    />
                  )}
                </Button>
              </li>
            );
          })}
        </ul>
      )}
      {options && (
        <Button
          type="button"
          variant="ghost"
          className={walletRevokeAction}
          onClick={() => onChange({ kind: "revoke", provider: panel.provider })}
        >
          <ShieldX aria-hidden="true" className="size-4" />
          Revocar acceso
        </Button>
      )}
      {!chooser && !options && (
        <>
          <div className="flex flex-col gap-3 rounded-[14px] bg-muted p-4">
            <div className="flex items-center gap-3">
              <WalletAvatar provider={panel.provider} />
              <div className="min-w-0">
                <p className="text-base/[21px] font-semibold">
                  {panel.provider.name}
                </p>
                <p className="mt-0.5 text-xs/4 text-muted-foreground">
                  Proveedor simulado
                </p>
              </div>
            </div>
            <dl className="grid gap-3">
              <div>
                <dt className="text-xs/4 font-medium text-muted-foreground">
                  {revoking ? "Permiso que se revoca" : "Acceso solicitado"}
                </dt>
                <dd className="mt-[3px] text-sm/4.5 font-medium">
                  Consultar saldos y movimientos
                  {panel.kind === "link" && panel.provider.supportsTransfers ? (
                    <label className="mt-3 flex items-center gap-2">
                      <input
                        key={panel.provider.id + String(open)}
                        type="checkbox"
                        ref={transfer}
                        disabled={busy}
                      />
                      Permitir transferencias entre mis cuentas
                    </label>
                  ) : (
                    panel.provider.supportsTransfers &&
                    panel.provider.scope === "TRANSFER" &&
                    " y transferir entre mis cuentas"
                  )}
                </dd>
              </div>
              <div>
                <dt className="text-xs/4 font-medium text-muted-foreground">
                  {revoking ? "Cuentas incluidas" : "Vigencia"}
                </dt>
                <dd className="mt-[3px] text-sm/4.5 font-medium">
                  {revoking
                    ? panel.provider.accounts.map(
                        ({ id, currency, maskedRef }) => (
                          <span key={id} className="block">
                            Cuenta en {currency} ···· {lastFour(maskedRef)}
                          </span>
                        ),
                      )
                    : // [MOCK-DEMO-INACTIVO] antes: "Hasta el 8 dic 2026 a las 10:46" (fija)
                      renewing && panel.provider.expiresAt
                      ? `Venció: ${formatInstant(panel.provider.expiresAt)}. Al renovar empieza un nuevo período.`
                      : "La define el consentimiento; la ves en la tarjeta al vincular."}
                </dd>
              </div>
            </dl>
          </div>
          {!revoking && (
            <p className="text-[13px]/4.5 text-muted-foreground">
              Podés revocar el acceso desde Billeteras.
            </p>
          )}
        </>
      )}
      <div className="flex flex-wrap justify-end gap-2">
        <Button
          type="button"
          variant="secondary"
          disabled={busy}
          className={`${action} text-[11px]`}
          onClick={back ? () => onChange({ kind: "choose" }) : onClose}
        >
          {back ? (
            <ArrowLeft aria-hidden="true" className="size-4" />
          ) : (
            <CircleX aria-hidden="true" className="size-4" />
          )}
          {back ? "Volver" : "Cancelar"}
        </Button>
        {!chooser && !options && (
          <Button
            type="button"
            disabled={busy}
            data-guide-target={revoking ? undefined : "consent"}
            variant={revoking ? "ghost" : "default"}
            className={`${action} ${revoking ? "bg-destructive text-destructive-foreground hover:bg-destructive/90 hover:text-destructive-foreground" : "px-3.5"} font-semibold`}
            onClick={() =>
              onConfirm(
                panel.kind,
                panel.provider,
                panel.provider.supportsTransfers && transfer.current?.checked
                  ? "TRANSFER"
                  : "READ",
              )
            }
          >
            {revoking ? (
              <ShieldX aria-hidden="true" className="size-4" />
            ) : (
              <ShieldCheck aria-hidden="true" className="size-4" />
            )}
            {revoking ? "Revocar" : renewing ? "Renovar" : "Autorizar"}
          </Button>
        )}
      </div>
    </div>
  );

  if (preview)
    return (
      <div className="pointer-events-none absolute inset-0 bg-[#15151548]">
        <div className="absolute inset-x-0 bottom-0 flex max-h-[90%] flex-col gap-3 rounded-t-[24px] bg-card pt-2 md:inset-auto md:top-1/2 md:left-1/2 md:w-[min(29rem,calc(100%-2rem))] md:-translate-x-1/2 md:-translate-y-1/2 md:gap-0 md:rounded-[20px] md:pt-6">
          <span className="mx-auto h-1 w-[38px] rounded-full bg-input md:hidden" />
          {contents}
        </div>
      </div>
    );

  return compact ? (
    <Drawer open={open} onOpenChange={changeOpen} showSwipeHandle>
      <DrawerContent
        initialFocus={heading}
        finalFocus={finalFocus}
        aria-busy={busy}
        overlayClassName={overlay}
        className="gap-3 bg-card pt-2 data-[swipe-direction=down]:rounded-t-[24px] data-[swipe-direction=down]:border-0 motion-reduce:transition-none [&_[data-slot=drawer-swipe-handle]]:items-center [&_[data-slot=drawer-swipe-handle]]:after:w-[38px] [&_[data-slot=drawer-swipe-handle]]:after:bg-input"
      >
        {contents}
      </DrawerContent>
    </Drawer>
  ) : (
    <Dialog open={open} onOpenChange={changeOpen}>
      <DialogContent
        initialFocus={heading}
        finalFocus={finalFocus}
        aria-busy={busy}
        showCloseButton={false}
        overlayClassName={overlay}
        className="flex max-h-[calc(100dvh-2rem)] max-w-[min(29rem,calc(100%-2rem))] flex-col gap-0 rounded-[20px] bg-card p-0 pt-6 ring-0 motion-reduce:animate-none! sm:max-w-116"
      >
        {contents}
      </DialogContent>
    </Dialog>
  );
}
