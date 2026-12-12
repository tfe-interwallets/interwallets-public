import {
  Activity,
  CalendarRange,
  ChevronDown,
  CircleCheck,
  Funnel,
  FunnelX,
  RotateCw,
  Wallet,
  X,
} from "lucide-react";
import { useRef, useState, type ComponentProps, type ReactNode } from "react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Dialog, DialogContent, DialogTitle } from "@/components/ui/dialog";
import {
  Drawer,
  DrawerContent,
  DrawerTitle,
  DrawerTrigger,
} from "@/components/ui/drawer";
import {
  Popover,
  PopoverContent,
  PopoverTitle,
  PopoverTrigger,
} from "@/components/ui/popover";
import { movementStatuses } from "@/lib/movements/demo-movements";
import {
  emptyMovementFilters,
  formatMovementRange,
  getMovementFilterChips,
  type MovementDateFilter,
  type MovementFilters,
} from "@/lib/movements/movement-filters";
import type {
  AccountCatalog,
  CatalogWallet,
} from "@/lib/providers/account-catalog";
import { cn } from "@/lib/utils";
import { MovementsDatePicker } from "./movements-date-picker";
import { useCompactMovements } from "./use-compact-movements";

function toggle<T>(items: T[], item: T) {
  return items.includes(item)
    ? items.filter((entry) => entry !== item)
    : [...items, item];
}

function FilterCheckbox({
  insetStroke = false,
  ...props
}: ComponentProps<typeof Checkbox> & { insetStroke?: boolean }) {
  return (
    <Checkbox
      {...props}
      className="size-4 rounded-[4px] border-0 bg-transparent data-checked:bg-transparent [&_[data-slot=checkbox-indicator]]:relative [&_[data-slot=checkbox-indicator]>svg]:size-3"
      render={(root, state) => (
        <span {...root}>
          <svg
            aria-hidden="true"
            width="18"
            height="18"
            viewBox="0 0 18 18"
            className="pointer-events-none absolute -inset-px"
          >
            <rect
              x={insetStroke ? 1.5 : 1}
              y={insetStroke ? 1.5 : 1}
              width={insetStroke ? 15 : 16}
              height={insetStroke ? 15 : 16}
              rx={insetStroke ? 3.5 : 4}
              className={
                state.checked || state.indeterminate
                  ? "fill-primary stroke-primary"
                  : "fill-card stroke-checkbox-border"
              }
            />
          </svg>
          {root.children}
        </span>
      )}
    />
  );
}

const dateButtonClass =
  "h-10 min-w-0 shrink cursor-pointer rounded-[7px] border-0 bg-muted px-3 text-center text-xs leading-4 font-semibold whitespace-normal text-muted-foreground hover:bg-secondary aria-pressed:bg-accent aria-pressed:text-accent-foreground aria-pressed:hover:bg-accent max-[374px]:px-[3px] md:h-7";

const filterIcons = { date: CalendarRange, wallet: Wallet, status: Activity };

export function MovementsFilterChips({
  value,
  catalog,
  onChange,
}: {
  value: MovementFilters;
  /** Providers and accounts the chips can name (Integración 3: no fixed catalog). */
  catalog: AccountCatalog;
  onChange: (filters: MovementFilters) => void;
}) {
  const chips = getMovementFilterChips(value, catalog);
  if (!chips.length) return null;
  return (
    <div
      className="flex flex-wrap items-center gap-x-1.5 gap-y-0.5"
      aria-label="Filtros aplicados"
      role="group"
    >
      {chips.map(({ kind, label, remove }) => {
        const Icon = filterIcons[kind];
        return (
          <Button
            key={label}
            type="button"
            variant="ghost"
            aria-label={`Quitar ${label}`}
            className="min-h-[34px] max-w-full cursor-pointer gap-[5px] rounded-[16px] border-0 bg-secondary px-2.5 text-xs whitespace-normal text-foreground hover:bg-accent md:h-[30px] md:min-h-[30px]"
            onClick={() => onChange(remove)}
          >
            <Icon aria-hidden="true" className="size-[13px] text-[#5c584e]" />
            <span className="min-w-0">{label}</span>
            <X
              aria-hidden="true"
              className="size-[13px] shrink-0 text-[#5c584e]"
            />
          </Button>
        );
      })}
      <Button
        type="button"
        variant="ghost"
        className="h-11 cursor-pointer gap-[5px] rounded-[17px] border-0 px-2.5 text-xs font-semibold hover:bg-secondary md:h-9"
        onClick={() => onChange(emptyMovementFilters)}
      >
        <FunnelX aria-hidden="true" className="size-3.5" />
        Limpiar filtros
      </Button>
    </div>
  );
}

export function MovementsFilters({
  value,
  catalog,
  onChange,
  showWallets = true,
}: {
  value: MovementFilters;
  /** Providers and accounts offered in the "Billeteras y cuentas" fieldset. */
  catalog: AccountCatalog;
  onChange: (filters: MovementFilters) => void;
  showWallets?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [calendarOpen, setCalendarOpen] = useState(false);
  const [draft, setDraft] = useState(value);
  const [expanded, setExpanded] = useState<string[]>([]);
  const compact = useCompactMovements();
  const filterBody = useRef<HTMLDivElement>(null);
  const active = Boolean(
    value.date || value.accounts.length || value.statuses.length,
  );
  const edited = JSON.stringify(value) !== JSON.stringify(draft);

  function changeOpen(next: boolean) {
    if (next) {
      setDraft(value);
      setExpanded(
        catalog
          .filter(
            (wallet) =>
              wallet.accounts.length > 1 &&
              wallet.accounts.some(({ id }) => value.accounts.includes(id)) &&
              !value.wallets.includes(wallet.id),
          )
          .map(({ id }) => id),
      );
    } else setCalendarOpen(false);
    setOpen(next);
  }

  function toggleWallet(wallet: CatalogWallet) {
    const ids = wallet.accounts.map(({ id }) => id);
    const checked = ids.every((id) => draft.accounts.includes(id));
    setDraft({
      ...draft,
      accounts: checked
        ? draft.accounts.filter((id) => !ids.includes(id))
        : Array.from(new Set([...draft.accounts, ...ids])),
      wallets: checked
        ? draft.wallets.filter((id) => id !== wallet.id)
        : Array.from(new Set([...draft.wallets, wallet.id])),
    });
  }

  function applyDate(date: MovementDateFilter | null) {
    setDraft({ ...draft, date });
    setCalendarOpen(false);
  }

  const trigger = (
    <Button
      type="button"
      variant="ghost"
      className="h-11 w-20.5 shrink-0 cursor-pointer gap-1.5 rounded-full border-0 bg-secondary px-2.75 text-[0.8125rem] font-semibold text-[#33312b] hover:bg-accent aria-expanded:bg-accent aria-expanded:text-[#33312b] data-[active=true]:bg-accent data-[active=true]:text-[#33312b] md:h-10"
      data-active={active}
    />
  );
  const triggerLabel = (
    <>
      <Funnel aria-hidden="true" className="size-3.5" />
      Filtros
    </>
  );
  const calendar = calendarOpen ? (
    <MovementsDatePicker
      date={draft.date?.kind === "custom" ? draft.date : null}
      onDone={applyDate}
      onCancel={() => setCalendarOpen(false)}
    />
  ) : null;
  const customActive = draft.date?.kind === "custom" || calendarOpen;
  const dateTrigger = (
    <Button
      type="button"
      variant="ghost"
      className={dateButtonClass}
      aria-pressed={customActive}
    />
  );
  const fields = (title: ReactNode) => (
    <div
      ref={filterBody}
      className="flex min-h-0 min-w-0 flex-col gap-3 md:gap-[13px]"
    >
      {title}
      <fieldset className="min-w-0">
        <legend className="mb-1.5 text-[13px] leading-[17px] font-semibold">
          Fecha
        </legend>
        <div className="MovementsPeriods">
          <Button
            type="button"
            variant="ghost"
            className={dateButtonClass}
            aria-pressed={!calendarOpen && draft.date?.kind === "week"}
            onClick={() =>
              setDraft({
                ...draft,
                date: draft.date?.kind === "week" ? null : { kind: "week" },
              })
            }
          >
            Últimos 7 días
          </Button>
          <Button
            type="button"
            variant="ghost"
            className={dateButtonClass}
            aria-pressed={!calendarOpen && draft.date?.kind === "month"}
            onClick={() =>
              setDraft({
                ...draft,
                date: draft.date?.kind === "month" ? null : { kind: "month" },
              })
            }
          >
            Últimos 30 días
          </Button>
          {compact ? (
            <Button
              type="button"
              variant="ghost"
              className={dateButtonClass}
              aria-pressed={customActive}
              onClick={() => setCalendarOpen(true)}
            >
              Personalizado
            </Button>
          ) : (
            <Popover open={calendarOpen} onOpenChange={setCalendarOpen}>
              <PopoverTrigger render={dateTrigger}>
                Personalizado
              </PopoverTrigger>
              <PopoverContent
                anchor={filterBody}
                side="left"
                align="start"
                alignOffset={40}
                sideOffset={28}
                className="MovementsFilterPopover min-h-[min(386px,calc(100dvh-2rem))] w-[302px] max-w-[calc(100vw-2rem)] rounded-[17px] bg-card p-2 shadow-[0_3px_17px_#15151516] ring-0"
                aria-label="Rango de fechas"
              >
                {calendar}
              </PopoverContent>
            </Popover>
          )}
        </div>
        {draft.date?.kind === "custom" && (
          <p className="mt-1.5 text-xs font-medium text-foreground">
            {formatMovementRange(draft.date, true)}
          </p>
        )}
      </fieldset>
      {showWallets && (
        <fieldset className="min-w-0">
          <legend className="mb-[5px] text-[13px] leading-[17px] font-semibold">
            Billeteras y cuentas
          </legend>
          {catalog.map((wallet) => {
            const selected = wallet.accounts.filter(({ id }) =>
              draft.accounts.includes(id),
            ).length;
            const showAccounts = expanded.includes(wallet.id);
            return (
              <div key={wallet.id}>
                <div className="flex items-center justify-between">
                  <label className="flex h-11 flex-1 cursor-pointer items-center gap-2 text-[13px] leading-[17px] font-medium md:h-9 lg:h-[30px]">
                    <FilterCheckbox
                      checked={selected === wallet.accounts.length}
                      indeterminate={
                        selected > 0 && selected < wallet.accounts.length
                      }
                      onCheckedChange={() => toggleWallet(wallet)}
                    />
                    {wallet.name}
                  </label>
                  {wallet.accounts.length > 1 && (
                    <Button
                      type="button"
                      variant="ghost"
                      aria-label={`${wallet.accounts.length} cuentas de ${wallet.name}`}
                      aria-expanded={showAccounts}
                      aria-controls={`movement-accounts-${wallet.id}`}
                      className="h-11 cursor-pointer gap-1 rounded-[15px] border-0 px-2 text-xs font-normal text-muted-foreground hover:bg-secondary aria-expanded:bg-transparent aria-expanded:hover:bg-secondary md:h-9 lg:h-[30px]"
                      onClick={() => setExpanded(toggle(expanded, wallet.id))}
                    >
                      {wallet.accounts.length} cuentas{" "}
                      <ChevronDown
                        aria-hidden="true"
                        className={cn(
                          "size-4 text-[#5c584e]",
                          showAccounts && "rotate-180",
                        )}
                      />
                    </Button>
                  )}
                </div>
                {wallet.accounts.length > 1 && (
                  <div
                    id={`movement-accounts-${wallet.id}`}
                    hidden={!showAccounts}
                    className="pb-0.5 pl-6"
                  >
                    {wallet.accounts.map((account) => (
                      <label
                        key={account.id}
                        className="flex h-11 cursor-pointer items-center gap-2 text-[13px] leading-[17px] md:h-9 lg:h-[30px]"
                      >
                        <FilterCheckbox
                          checked={draft.accounts.includes(account.id)}
                          onCheckedChange={() =>
                            setDraft({
                              ...draft,
                              accounts: toggle(draft.accounts, account.id),
                              wallets: draft.wallets.filter(
                                (id) => id !== wallet.id,
                              ),
                            })
                          }
                        />
                        {account.name}
                        <span className="text-xs text-muted-foreground">
                          ···· {account.lastFour}
                        </span>
                      </label>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </fieldset>
      )}
      <fieldset>
        <legend className="mb-1 text-[13px] leading-[17px] font-semibold">
          Estado
        </legend>
        {(["completed", "rejected", "pending"] as const).map((status) => (
          <label
            key={status}
            className="flex h-10 cursor-pointer items-center gap-2 text-[13px] leading-[17px] font-medium not-last:mb-1 md:h-6"
          >
            <FilterCheckbox
              insetStroke
              checked={draft.statuses.includes(status)}
              onCheckedChange={() =>
                setDraft({ ...draft, statuses: toggle(draft.statuses, status) })
              }
            />
            {movementStatuses[status]}
          </label>
        ))}
      </fieldset>
      <div className="flex justify-between gap-2 md:justify-end">
        <Button
          type="button"
          variant="ghost"
          className="h-11 cursor-pointer gap-1.5 rounded-[17px] border-0 px-[13px] text-xs font-semibold text-muted-foreground hover:bg-secondary md:h-[34px]"
          onClick={() => setDraft(emptyMovementFilters)}
        >
          <RotateCw aria-hidden="true" className="size-3.5" />
          Restablecer
        </Button>
        <Button
          type="button"
          className="h-11 cursor-pointer gap-1.5 rounded-[17px] border-0 px-[13px] text-xs font-semibold hover:bg-[#ebcb51] disabled:bg-secondary disabled:text-[#817d74] disabled:opacity-100 md:h-[34px]"
          disabled={!edited && !active}
          onClick={() => {
            onChange(draft);
            changeOpen(false);
          }}
        >
          <CircleCheck aria-hidden="true" className="size-3.5" />
          Aplicar
        </Button>
      </div>
    </div>
  );

  if (compact) {
    return (
      <>
        <Drawer
          open={open && !calendarOpen}
          onOpenChange={changeOpen}
          showSwipeHandle
        >
          <DrawerTrigger render={trigger}>{triggerLabel}</DrawerTrigger>
          <DrawerContent
            className="MovementsFilterDrawer gap-3 bg-card pt-3.5 motion-reduce:transition-none"
            overlayClassName="bg-[#15151548] supports-backdrop-filter:backdrop-blur-none"
          >
            <div className="min-h-0 overflow-y-auto px-5 pb-[max(1.25rem,env(safe-area-inset-bottom))]">
              {fields(
                <DrawerTitle className="text-[17px] leading-[22px] font-semibold">
                  Filtros
                </DrawerTitle>,
              )}
            </div>
          </DrawerContent>
        </Drawer>
        <Dialog open={calendarOpen} onOpenChange={setCalendarOpen}>
          <DialogContent
            showCloseButton={false}
            overlayClassName="bg-[#15151548] supports-backdrop-filter:backdrop-blur-none"
            className="max-h-[calc(100dvh-2rem)] min-h-[min(386px,calc(100dvh-2rem))] w-[min(302px,calc(100%-2rem))] gap-0 overflow-y-auto rounded-[17px] bg-card p-2 shadow-[0_3px_17px_#15151516] ring-0"
          >
            <DialogTitle className="sr-only">Rango de fechas</DialogTitle>
            {calendar}
          </DialogContent>
        </Dialog>
      </>
    );
  }

  return (
    <Popover open={open} onOpenChange={changeOpen}>
      <PopoverTrigger render={trigger}>{triggerLabel}</PopoverTrigger>
      <PopoverContent
        side="bottom"
        align="end"
        sideOffset={9}
        className="MovementsFilterPopover w-92.5 max-w-[calc(100vw-2rem)] rounded-[15px] bg-card p-4 shadow-[0_5px_14px_#1515151c] ring-0"
      >
        {fields(
          <PopoverTitle className="text-[17px] leading-[22px] font-semibold">
            Filtros
          </PopoverTitle>,
        )}
      </PopoverContent>
    </Popover>
  );
}
