import {
  ArrowLeft,
  ArrowRight,
  Check,
  ChevronDown,
  Send,
  X,
} from "lucide-react";
import { useRef, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Drawer,
  DrawerClose,
  DrawerContent,
  DrawerDescription,
  DrawerTitle,
  DrawerTrigger,
} from "@/components/ui/drawer";
import { Input } from "@/components/ui/input";
import {
  Popover,
  PopoverContent,
  PopoverTitle,
  PopoverTrigger,
} from "@/components/ui/popover";
import { formatBalance } from "@/lib/balances/demo-balances";
import {
  movementAccount,
  type MovementAccountId,
} from "@/lib/movements/demo-movements";
import {
  parseTransferAmount,
  transferAccounts,
  type TransferDraft,
  type TransferSnapshot,
} from "@/lib/transfers/demo-transfers";
import { cn } from "@/lib/utils";
import { AnimatedBalance } from "../../_components/animated-balance";
import { useCompactMovements } from "../../movements/_components/use-compact-movements";

const transferPanel =
  "rounded-[18px] bg-card px-[18px] pt-5 pb-[18px] md:px-[22px] md:pt-6 md:pb-[22px] lg:px-7 lg:pt-[30px] lg:pb-7";
const pill =
  "h-11 cursor-pointer gap-1.5 rounded-full border-0 px-3.5 text-[0.8125rem] font-semibold disabled:bg-secondary disabled:text-muted-foreground disabled:opacity-100";
const overlay =
  "bg-[#15151548] supports-backdrop-filter:backdrop-blur-none motion-reduce:transition-none";
const pickerFocus =
  "border border-solid border-transparent focus-visible:border-ring focus-visible:ring-0";

function AccountIdentity({
  id,
  direction,
  inPicker = false,
}: {
  id: MovementAccountId;
  direction?: string;
  inPicker?: boolean;
}) {
  const identity = movementAccount(id);
  if (!identity) return null;
  const { account, wallet } = identity;
  return (
    <>
      <span
        aria-hidden="true"
        className={cn(
          "grid size-9 shrink-0 place-items-center rounded-lg text-[17px]/[22px] font-semibold",
          inPicker && "text-[#33312b]",
          {
            sauce: "bg-success",
            junco: "bg-accent",
            ceibo: "bg-destructive-surface",
          }[wallet.id],
        )}
      >
        {wallet.name.slice(0, 1)}
      </span>
      <span className="min-w-0 text-left">
        <span className="block text-sm/[18px] font-semibold">
          {direction && (
            <span className="mr-1 text-[13px] font-medium text-muted-foreground">
              {direction}
            </span>
          )}
          {wallet.name}
        </span>
        <span className="mt-0.5 block text-xs/4 font-medium text-muted-foreground">
          {account.name} ···· {account.lastFour}
        </span>
      </span>
    </>
  );
}

function AccountPicker({
  label,
  placeholder,
  selected,
  options,
  balances,
  disabled,
  onSelect,
}: {
  label: string;
  placeholder: string;
  selected?: MovementAccountId;
  options: MovementAccountId[];
  balances?: TransferSnapshot["balances"];
  disabled: boolean;
  onSelect: (id: MovementAccountId) => void;
}) {
  const compact = useCompactMovements();
  const [open, setOpen] = useState(false);
  const anchor = useRef<HTMLButtonElement>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  const trigger = (
    <Button
      ref={anchor}
      type="button"
      variant="ghost"
      aria-label={
        selected
          ? `${label}: ${movementAccount(selected)?.wallet.name}, ${movementAccount(selected)?.account.name}`
          : label
      }
      disabled={disabled}
      className={cn(
        pickerFocus,
        "h-[62px] w-full cursor-pointer justify-start gap-2.5 rounded-[11px] bg-muted px-[13px] text-[13px]/[17px] font-medium text-muted-foreground hover:bg-secondary disabled:bg-muted/60 disabled:opacity-70",
      )}
    />
  );
  const value = (
    <>
      {selected ? (
        <AccountIdentity id={selected} />
      ) : (
        <span>{placeholder}</span>
      )}
      <ChevronDown
        aria-hidden="true"
        className="ml-auto size-[15px] shrink-0"
      />
    </>
  );
  const choices = (
    <ul className="grid gap-[3px]">
      {options.map((id) => {
        const chosen = id === selected;
        return (
          <li key={id}>
            <Button
              type="button"
              variant="ghost"
              aria-pressed={chosen}
              className={cn(
                pickerFocus,
                "h-auto min-h-14 w-full cursor-pointer justify-start gap-[9px] rounded-[9px] px-[9px] py-[7px] whitespace-normal text-foreground hover:bg-muted aria-pressed:bg-secondary aria-pressed:hover:bg-secondary",
              )}
              onClick={() => {
                onSelect(id);
                setOpen(false);
              }}
            >
              <AccountIdentity id={id} inPicker />
              {balances && (
                <span className="ml-auto shrink-0 text-xs/4 font-semibold tabular-nums">
                  {formatBalance(balances[id] ?? 0)}
                </span>
              )}
              <span
                aria-hidden="true"
                className={cn(
                  "size-4 shrink-0 text-[#33312b]",
                  !balances && "ml-auto",
                )}
              >
                {chosen && <Check className="size-4" />}
              </span>
            </Button>
          </li>
        );
      })}
    </ul>
  );

  return (
    <div className="min-w-0">
      <p className="mb-1.5 text-[13px]/[17px] font-semibold">{label}</p>
      {compact ? (
        <Drawer open={open} onOpenChange={setOpen} showSwipeHandle>
          <DrawerTrigger render={trigger}>{value}</DrawerTrigger>
          <DrawerContent
            initialFocus={heading}
            overlayClassName={overlay}
            className="gap-4 bg-card pt-3 data-[swipe-direction=down]:rounded-t-[24px] data-[swipe-direction=down]:border-0 motion-reduce:transition-none [&_[data-slot=drawer-swipe-handle]]:h-1 [&_[data-slot=drawer-swipe-handle]]:items-center [&_[data-slot=drawer-swipe-handle]]:after:w-[38px] [&_[data-slot=drawer-swipe-handle]]:after:bg-input"
          >
            <div className="grid min-h-0 gap-4 overflow-y-auto px-5 pb-[max(1.25rem,env(safe-area-inset-bottom))]">
              <header className="flex items-center justify-between gap-2">
                <DrawerTitle
                  ref={heading}
                  tabIndex={-1}
                  className="text-[21px]/[27px] font-semibold tracking-tight outline-none"
                >
                  {label}
                </DrawerTitle>
                <DrawerClose
                  aria-label="Cerrar selección"
                  render={
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      className={cn(
                        pickerFocus,
                        "size-11 cursor-pointer rounded-full text-[#5c584e]",
                      )}
                    />
                  }
                >
                  <X aria-hidden="true" className="size-4" />
                </DrawerClose>
              </header>
              {choices}
            </div>
          </DrawerContent>
        </Drawer>
      ) : (
        <Popover open={open} onOpenChange={setOpen}>
          <PopoverTrigger render={trigger}>{value}</PopoverTrigger>
          <PopoverContent
            anchor={anchor}
            align="start"
            sideOffset={4}
            className="max-h-[calc(100dvh-2rem)] w-(--anchor-width) max-w-[calc(100vw-2rem)] overflow-y-auto rounded-[12px] bg-[#fcfbf9] p-[5px] shadow-[0_3px_12px_#15151510] ring-0 motion-reduce:animate-none!"
          >
            <PopoverTitle className="sr-only">{label}</PopoverTitle>
            {choices}
          </PopoverContent>
        </Popover>
      )}
    </div>
  );
}

export function TransferForm({
  snapshot,
  origin,
  destination,
  amount,
  onOrigin,
  onDestination,
  onAmount,
  onReview,
  busy,
}: {
  snapshot: TransferSnapshot | null;
  origin?: MovementAccountId;
  destination?: MovementAccountId;
  amount: string;
  onOrigin: (id: MovementAccountId) => void;
  onDestination: (id: MovementAccountId) => void;
  onAmount: (amount: string) => void;
  onReview: (draft: TransferDraft, trigger: HTMLButtonElement | null) => void;
  busy: boolean;
}) {
  const [touched, setTouched] = useState(false);
  const action = useRef<HTMLButtonElement>(null);
  const amountField = useRef<HTMLInputElement>(null);
  const balances = snapshot?.balances ?? {};
  const options = transferAccounts.filter((id) => balances[id] !== undefined);
  const destinations = options.filter((id) => id !== origin);
  const available = origin ? (balances[origin] ?? 0) : 0;
  const provider = origin && movementAccount(origin)?.wallet.name;
  const result = parseTransferAmount(amount, available);
  const emptyDestination = Boolean(origin && !destinations.length);
  const invalid = touched && Boolean(origin && destination) && result.error;
  const messages = {
    required: "Ingresá el importe de la transferencia.",
    positive: "Ingresá un importe mayor que cero.",
    format: "Usá un importe como 12.500,00.",
    precision: "Usá hasta dos decimales.",
    balance: `El importe supera el saldo disponible de ${provider}.`,
  };

  function review(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!origin || !destination || busy) return;
    if (result.error) {
      setTouched(true);
      amountField.current?.focus();
      return;
    }
    onReview(
      { account: origin, destination, cents: result.cents },
      action.current,
    );
  }

  return (
    <form
      className="grid items-start gap-3 md:gap-4 lg:grid-cols-[1.655fr_1fr]"
      onSubmit={review}
      noValidate
    >
      <section
        className={cn(transferPanel, "grid gap-3 lg:gap-4")}
        aria-label="Cuentas"
      >
        <h2 className="text-base/[21px] font-semibold tracking-[-0.4px] lg:text-lg/[23px]">
          Cuentas
        </h2>
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-1 lg:gap-4">
          <AccountPicker
            label="Cuenta de origen"
            placeholder="Elegí una cuenta"
            selected={origin}
            options={options}
            balances={balances}
            disabled={!snapshot || !options.length || busy}
            onSelect={onOrigin}
          />
          <div className="min-w-0">
            <AccountPicker
              label="Cuenta de destino"
              placeholder={
                !origin
                  ? "Elegí primero el origen"
                  : emptyDestination
                    ? "Sin cuentas disponibles"
                    : "Elegí una cuenta"
              }
              selected={destination}
              options={destinations}
              disabled={!origin || emptyDestination || busy}
              onSelect={onDestination}
            />
            {emptyDestination && (
              <p className="mt-1.5 text-[13px]/[17px] text-muted-foreground">
                No hay otra cuenta en ARS disponible para este origen.
              </p>
            )}
          </div>
        </div>
      </section>
      <section
        className={cn(transferPanel, "grid gap-3 lg:gap-4")}
        aria-labelledby="transfer-amount-label"
      >
        <label
          id="transfer-amount-label"
          htmlFor="transfer-amount"
          className="text-base/[21px] font-semibold tracking-[-0.4px] lg:text-lg/[23px]"
        >
          Importe
        </label>
        <div>
          <div
            className={cn(
              "flex h-[62px] items-center gap-3 rounded-[12px] border border-transparent bg-muted px-[13px] outline-none",
              invalid
                ? "border-error-border bg-destructive-surface/45 has-[:focus-visible]:outline-1 has-[:focus-visible]:outline-error-border has-[:focus-visible]:outline-solid"
                : "focus-within:border-ring",
            )}
          >
            <span className="w-8 shrink-0 border-r border-[#eeede8] text-xs/4 font-semibold text-muted-foreground">
              ARS
            </span>
            <Input
              id="transfer-amount"
              ref={amountField}
              type="text"
              inputMode="decimal"
              value={amount}
              onChange={(event) => onAmount(event.target.value)}
              onBlur={() => {
                if (amount.trim()) setTouched(true);
              }}
              autoComplete="off"
              placeholder="0,00"
              maxLength={24}
              aria-invalid={Boolean(invalid)}
              aria-describedby={invalid ? "transfer-amount-error" : undefined}
              disabled={busy}
              className="h-full min-w-0 rounded-none border-0 bg-transparent px-0 text-[22px] font-medium tabular-nums shadow-none focus-visible:ring-0 aria-invalid:focus-visible:outline-none md:text-[22px]"
            />
          </div>
          {invalid && (
            <p
              id="transfer-amount-error"
              role="alert"
              className="mt-1.5 text-[13px]/[17px] text-error-text"
            >
              {messages[invalid]}
            </p>
          )}
        </div>
        <dl className="grid gap-2 text-[13px]/[17px]">
          {provider && (
            <div className="flex items-baseline justify-between gap-2">
              <dt className="text-muted-foreground">
                Disponible en {provider}
              </dt>
              <dd className="text-right font-semibold tabular-nums">
                <AnimatedBalance key={origin} cents={available} />
              </dd>
            </div>
          )}
          <div className="flex items-baseline justify-between gap-2">
            <dt className="text-muted-foreground">Comisión</dt>
            <dd className="font-semibold tabular-nums">{formatBalance(0)}</dd>
          </div>
        </dl>
        <Button
          ref={action}
          type="submit"
          aria-haspopup="dialog"
          disabled={!origin || !destination || busy}
          className={cn(pill, "w-full text-sm md:w-fit md:justify-self-end")}
        >
          Revisar transferencia{" "}
          <ArrowRight aria-hidden="true" className="size-[15px]" />
        </Button>
      </section>
    </form>
  );
}

export function TransferConfirmation({
  draft,
  open,
  sending,
  onBack,
  onConfirm,
  onClosed,
  finalFocus,
}: {
  draft: TransferDraft;
  open: boolean;
  sending: boolean;
  onBack: () => void;
  onConfirm: () => void;
  onClosed: () => void;
  finalFocus: () => HTMLElement | null;
}) {
  const compact = useCompactMovements();
  const heading = useRef<HTMLHeadingElement>(null);
  const Title = compact ? DrawerTitle : DialogTitle;
  const Description = compact ? DrawerDescription : DialogDescription;
  const changeOpen = (next: boolean) => {
    if (!next && !sending) onBack();
  };
  const changeComplete = (next: boolean) => {
    if (!next) onClosed();
  };
  const grouped = (
    <div className="flex min-h-0 flex-col gap-4 overflow-y-auto overscroll-contain px-5 pb-[max(1.25rem,env(safe-area-inset-bottom))] md:px-6 md:pb-6">
      <Title
        ref={heading}
        tabIndex={-1}
        className="text-[23px]/[31px] font-semibold tracking-[-0.65px] outline-none"
      >
        Confirmar transferencia
      </Title>
      <div>
        <p className="text-[13px]/[17px] font-medium text-muted-foreground">
          Importe a transferir
        </p>
        <p className="mt-1 text-[30px]/[44px] font-semibold tracking-[-0.8px] tabular-nums">
          ARS {formatBalance(draft.cents).slice(2)}
        </p>
      </div>
      <div className="grid gap-3 rounded-[14px] bg-muted p-3.5">
        <div className="flex items-center gap-2.5">
          <AccountIdentity id={draft.account} direction="Desde" />
        </div>
        <div className="flex items-center gap-2.5">
          <AccountIdentity id={draft.destination} direction="Hacia" />
        </div>
      </div>
      <dl className="flex items-baseline justify-between gap-2 text-sm/4.5">
        <dt className="text-muted-foreground">Comisión</dt>
        <dd className="font-semibold">{formatBalance(0)}</dd>
      </dl>
      <Description className="text-[13px]/[17px]">
        Al confirmar, se enviará la transferencia simulada.
      </Description>
      <div className="flex flex-wrap justify-end gap-2">
        <Button
          type="button"
          variant="secondary"
          disabled={sending}
          onClick={onBack}
          className={cn(pill, "px-3 text-[11px]")}
        >
          <ArrowLeft aria-hidden="true" className="size-[15px]" /> Volver
        </Button>
        <Button
          type="button"
          disabled={sending}
          onClick={onConfirm}
          className={pill}
        >
          <Send aria-hidden="true" className="size-[15px]" /> Confirmar
        </Button>
      </div>
    </div>
  );
  return compact ? (
    <Drawer
      open={open}
      onOpenChange={changeOpen}
      onOpenChangeComplete={changeComplete}
      showSwipeHandle
    >
      <DrawerContent
        initialFocus={heading}
        finalFocus={finalFocus}
        aria-busy={sending}
        overlayClassName={overlay}
        className="gap-3 bg-card pt-2 data-[swipe-direction=down]:rounded-t-[24px] data-[swipe-direction=down]:border-0 motion-reduce:transition-none [&_[data-slot=drawer-swipe-handle]]:items-center [&_[data-slot=drawer-swipe-handle]]:after:w-[38px] [&_[data-slot=drawer-swipe-handle]]:after:bg-input"
      >
        {grouped}
      </DrawerContent>
    </Drawer>
  ) : (
    <Dialog
      open={open}
      onOpenChange={changeOpen}
      onOpenChangeComplete={changeComplete}
    >
      <DialogContent
        initialFocus={heading}
        finalFocus={finalFocus}
        aria-busy={sending}
        showCloseButton={false}
        overlayClassName={overlay}
        className="flex max-h-[calc(100dvh-2rem)] w-[min(28.5rem,calc(100%-2rem))] flex-col gap-0 rounded-[20px] bg-card p-0 pt-6 ring-0 motion-reduce:animate-none! sm:max-w-none"
      >
        {grouped}
      </DialogContent>
    </Dialog>
  );
}
