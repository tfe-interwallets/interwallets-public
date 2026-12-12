import { LoaderCircle, RefreshCw, X } from "lucide-react";
import { useRef } from "react";
import { Button } from "@/components/ui/button";
import {
  Drawer,
  DrawerClose,
  DrawerContent,
  DrawerDescription,
  DrawerTitle,
} from "@/components/ui/drawer";
import {
  Sheet,
  SheetClose,
  SheetContent,
  SheetDescription,
  SheetTitle,
} from "@/components/ui/sheet";
import type { Movement } from "@/lib/movements/demo-movements";
import {
  findAccount,
  type AccountCatalog,
} from "@/lib/providers/account-catalog";
import { providerColor, providerInitial } from "@/lib/providers/provider-style";
import { cn } from "@/lib/utils";
import { formatBalance } from "@/lib/balances/demo-balances";
import {
  MovementAmount,
  MovementStatus,
  movementKindLabel,
  movementRecordDate,
  movementTime,
} from "./movement-display";
import { useCompactMovements } from "./use-compact-movements";

const overlay =
  "bg-[#15151548] supports-backdrop-filter:backdrop-blur-none motion-reduce:transition-none";

export function MovementDetail({
  movement,
  catalog,
  showAccount,
  open,
  onOpenChange,
  finalFocus,
  ownTransfer,
  preview = false,
}: {
  movement: Movement;
  /** Providers and accounts used to name the origin and destination. */
  catalog: AccountCatalog;
  showAccount: boolean;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  finalFocus: () => HTMLElement | null;
  preview?: boolean;
  ownTransfer?: {
    note: string;
    checking: boolean;
    onCheck: () => void;
  };
}) {
  const compact = useCompactMovements();
  const heading = useRef<HTMLHeadingElement>(null);
  const Title = preview ? "h2" : compact ? DrawerTitle : SheetTitle;
  const Description = preview
    ? "p"
    : compact
      ? DrawerDescription
      : SheetDescription;
  const Close = compact ? DrawerClose : SheetClose;
  const time = new Date(movement.occurredAt);
  const origin = findAccount(catalog, movement.account);
  const destination =
    movement.destination && findAccount(catalog, movement.destination);
  const transfer = Boolean(destination);
  const description =
    movement.kind === "transfer"
      ? "Transferencia entre billeteras propias"
      : movement.kind === "received"
        ? "Ingreso por transferencia"
        : movementKindLabel[movement.kind];
  const note =
    movement.status === "pending"
      ? "La billetera de destino todavía no confirmó la recepción."
      : movement.status === "rejected"
        ? "La billetera informó el rechazo sin indicar el motivo."
        : movement.kind === "service" || movement.kind === "debit"
          ? `El pago se registró en ${origin?.wallet.name}.`
          : // [MOCK-DEMO-INACTIVO] Integración 1 — antes: la cuenta «junco-savings» se nombraba por la cuenta.
            // `El importe se acreditó en ${origin?.account.id === "junco-savings" ? origin.account.name : origin?.wallet.name}.`
            `El importe se acreditó en ${origin?.wallet.name}.`;
  const content = (
    <div className="flex min-h-0 flex-col gap-3.5 overflow-y-auto overscroll-contain px-5 pb-[max(1.5rem,env(safe-area-inset-bottom))] md:gap-6 md:px-6.5">
      <header className="flex flex-col gap-1">
        <div className="flex min-h-11 items-center justify-between gap-[5px]">
          <Title
            ref={heading}
            tabIndex={-1}
            className="min-w-0 text-2xl/[1.3] font-semibold tracking-[-0.05rem] wrap-anywhere outline-none md:text-[1.8125rem]/[1.3] md:font-medium"
          >
            {movement.title}
          </Title>
          {preview ? (
            <Button
              variant="ghost"
              size="icon"
              className="size-11 shrink-0 rounded-full text-muted-foreground"
            >
              <X aria-hidden="true" className="size-4" />
            </Button>
          ) : (
            <Close
              aria-label="Cerrar detalle"
              render={
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-11 shrink-0 cursor-pointer rounded-full text-muted-foreground"
                />
              }
            >
              <X aria-hidden="true" className="size-4" />
            </Close>
          )}
        </div>
        <Description className="text-sm/4.5 font-medium">
          {description}
        </Description>
      </header>
      <div data-guide-target="status" className="flex flex-col gap-[7px]">
        <div className="flex min-h-6.5 flex-wrap items-center justify-between gap-2 text-[0.8125rem]/[17px] font-medium text-muted-foreground">
          <span>Importe en {movement.currency ?? "ARS"}</span>
          <MovementStatus
            status={movement.status}
            label={
              ownTransfer && movement.status === "pending"
                ? "Pendiente de verificación"
                : undefined
            }
            detail
          />
        </div>
        <p className="text-[2.125rem]/11 font-semibold tracking-[-0.08125rem] md:text-[2.375rem]/[1.3]">
          <MovementAmount
            movement={movement}
            accent={false}
            unsigned={Boolean(ownTransfer)}
          />
        </p>
        <p className="text-[0.8125rem]/[17px] text-muted-foreground">
          {ownTransfer?.note ?? note}
        </p>
      </div>
      {origin && (
        <dl className="flex flex-col gap-3 rounded-[16px] bg-muted p-3.5 text-sm/4.5">
          <MovementAccount
            account={origin}
            label={transfer ? "Desde" : showAccount ? "Cuenta" : "Billetera"}
            showAccount={showAccount}
          />
          {destination && (
            <MovementAccount
              account={destination}
              label="Hacia"
              showAccount={showAccount}
            />
          )}
        </dl>
      )}
      <dl className="grid gap-2.5 text-sm/4.5 font-medium">
        <div className="flex flex-wrap items-baseline justify-between gap-x-3">
          <dt className="text-[0.8125rem]/[17px] text-muted-foreground">
            Fecha y hora
          </dt>
          <dd>
            <time dateTime={movement.occurredAt}>
              {movementRecordDate(time)} · {movementTime.format(time)}
            </time>
          </dd>
        </div>
        <div
          className={
            ownTransfer
              ? "flex flex-wrap items-baseline justify-between gap-x-3"
              : "sr-only"
          }
        >
          <dt
            className={
              ownTransfer
                ? "text-[0.8125rem]/[17px] text-muted-foreground"
                : undefined
            }
          >
            Referencia
          </dt>
          <dd className="tabular-nums">{movement.id}</dd>
        </div>
        {ownTransfer && (
          <div className="flex flex-wrap items-baseline justify-between gap-x-3">
            <dt className="text-[0.8125rem]/[17px] text-muted-foreground">
              Comisión
            </dt>
            <dd>{formatBalance(0)}</dd>
          </div>
        )}
      </dl>
      {ownTransfer && movement.status === "pending" && (
        <Button
          type="button"
          variant={ownTransfer.checking ? "secondary" : "default"}
          className="h-11 w-fit cursor-pointer gap-1.5 rounded-full px-3.5 text-[0.8125rem] font-semibold disabled:opacity-100"
          disabled={ownTransfer.checking}
          onClick={ownTransfer.onCheck}
        >
          {ownTransfer.checking ? (
            <LoaderCircle
              aria-hidden="true"
              className="size-4 motion-safe:animate-spin"
            />
          ) : (
            <RefreshCw aria-hidden="true" className="size-[15px]" />
          )}
          {ownTransfer.checking ? "Consultando estado" : "Consultar estado"}
        </Button>
      )}
    </div>
  );

  if (preview)
    return (
      <div className="pointer-events-none absolute inset-0 bg-[#15151548]">
        <div className="absolute inset-x-0 bottom-0 flex max-h-[90%] flex-col gap-3.5 rounded-t-[17px] bg-card pt-2 md:inset-y-0 md:right-0 md:left-auto md:max-h-none md:w-[min(100%,23.5rem)] md:rounded-none md:pt-6.5 lg:w-108">
          <span className="mx-auto h-1 w-[38px] rounded-full bg-input md:hidden" />
          {content}
        </div>
      </div>
    );

  if (compact)
    return (
      <Drawer open={open} onOpenChange={onOpenChange} showSwipeHandle>
        <DrawerContent
          initialFocus={heading}
          finalFocus={finalFocus}
          className="MovementsDetailDrawer gap-3.5 bg-card pt-2 data-[swipe-direction=down]:rounded-t-[17px] data-[swipe-direction=down]:border-0 motion-reduce:transition-none"
          overlayClassName={overlay}
        >
          {content}
        </DrawerContent>
      </Drawer>
    );

  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent
        initialFocus={heading}
        finalFocus={finalFocus}
        showCloseButton={false}
        overlayClassName={overlay}
        className="bg-card pt-6.5 shadow-none data-[side=right]:w-[min(100%,23.5rem)] data-[side=right]:border-l-0 motion-reduce:transition-none data-[side=right]:sm:max-w-none lg:data-[side=right]:w-108"
      >
        {content}
      </SheetContent>
    </Sheet>
  );
}

function MovementAccount({
  account,
  label,
  showAccount,
}: {
  account: NonNullable<ReturnType<typeof findAccount>>;
  label: string;
  showAccount: boolean;
}) {
  return (
    <div className="flex items-center gap-2.5">
      <span
        aria-hidden="true"
        className={cn(
          "grid size-9 shrink-0 place-items-center rounded-lg text-[17px]/[22px] font-semibold text-[#33312b]",
          providerColor(account.wallet.id),
        )}
      >
        {providerInitial(account.wallet.name)}
      </span>
      <div className="min-w-0">
        <dt className="mr-[5px] inline text-[0.8125rem]/[17px] text-muted-foreground">
          {label}
        </dt>
        <dd className="inline font-semibold wrap-anywhere">
          {account.wallet.name}
          {showAccount && (
            <span className="mt-0.5 block text-[13px]/[17px] font-normal text-muted-foreground">
              {account.account.name} ···· {account.account.lastFour}
            </span>
          )}
        </dd>
      </div>
    </div>
  );
}
