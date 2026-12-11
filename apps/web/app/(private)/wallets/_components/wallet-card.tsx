import {
  Check,
  ChevronRight,
  Ellipsis,
  Minus,
  RotateCw,
  ShieldCheck,
  ShieldX,
} from "lucide-react";
import Link from "next/link";
import { useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import {
  Popover,
  PopoverContent,
  PopoverTitle,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Skeleton } from "@/components/ui/skeleton";
import {
  // [MOCK-DEMO-INACTIVO] Integración 1 — la hora y los saldos ahora vienen en el WalletSnapshot.
  // demoSyncTime,
  // walletAccountBalance,
  type WalletConnection,
  type WalletProvider,
  type WalletSnapshot,
} from "@/lib/wallets/demo-wallets";
import { cn } from "@/lib/utils";
import { AnimatedBalance } from "../../_components/animated-balance";

const providerColor = {
  sauce: "bg-success",
  junco: "bg-accent",
  ceibo: "bg-destructive-surface",
};

export function WalletAvatar({ provider }: { provider: WalletProvider }) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        "grid size-9 shrink-0 place-items-center rounded-lg text-[17px]/[22px] font-semibold text-[#33312b]",
        providerColor[provider.id],
      )}
    >
      {provider.name[0]}
    </span>
  );
}

const card =
  "flex min-w-0 flex-col gap-1.5 rounded-[18px] bg-card px-3 pt-2.5 pb-2 md:gap-3 md:px-3.5 md:pt-4 md:pb-3.5 lg:px-4.5 lg:pt-5 lg:pb-4.5";

export const walletRevokeAction =
  "h-11 w-full cursor-pointer justify-start gap-2.5 rounded-[10px] border-0 px-3 font-medium text-error-text hover:bg-destructive-surface hover:text-error-text";

export function WalletCard({
  provider,
  connection,
  balances,
  syncedAt,
  unavailable,
  syncing,
  compact,
  onOptions,
  onRevoke,
  onReactivate,
  onRetry,
}: {
  provider: WalletProvider;
  connection: WalletConnection;
  /** Balance in cents per account, from consent-service (`WalletSnapshot.balances`). */
  balances: WalletSnapshot["balances"];
  /** Last sync time `HH:mm`, from consent-service (`WalletSnapshot.syncedAt`). */
  syncedAt: string;
  unavailable: boolean;
  syncing: boolean;
  compact: boolean;
  onOptions: (trigger: HTMLButtonElement) => void;
  onRevoke: (trigger: HTMLButtonElement | null) => void;
  onReactivate: (trigger: HTMLButtonElement) => void;
  onRetry: () => void;
}) {
  const revoked = connection.status === "revoked";
  const options = useRef<HTMLButtonElement>(null);
  const [popoverOpen, setPopoverOpen] = useState(false);
  const Icon = revoked ? Minus : Check;
  const menuButton = (
    <Button
      ref={options}
      type="button"
      variant="ghost"
      size="icon"
      aria-label={`Opciones de ${provider.name}`}
      className="size-11 cursor-pointer rounded-full text-muted-foreground"
    />
  );

  return (
    <article aria-labelledby={`wallet-${provider.id}`} className={card}>
      <header
        className={cn(
          "flex min-w-0 items-center gap-2.25",
          revoked ? "min-h-[39px] lg:min-h-[41px]" : "min-h-11",
          unavailable && "max-[350px]:gap-1.5",
        )}
      >
        <WalletAvatar provider={provider} />
        <div className="min-w-0 flex-1">
          <h2
            id={`wallet-${provider.id}`}
            className={cn(
              "text-base/[21px] font-semibold",
              unavailable ? "lg:text-lg/[23px]" : "md:text-lg/[23px]",
            )}
          >
            {provider.name}
          </h2>
          <p
            className={cn(
              "mt-0.5 text-[11px]/[14px] text-muted-foreground",
              revoked ? "lg:mt-1" : unavailable ? "mt-1" : "md:mt-1",
              unavailable && "text-warning-foreground",
            )}
          >
            {revoked
              ? "Permiso retirado"
              : syncing
                ? "Consultando…"
                : unavailable
                  ? "Sin respuesta"
                  : // [MOCK-DEMO-INACTIVO] antes: `Sincronizado a las ${demoSyncTime}`
                    `Sincronizado a las ${syncedAt}`}
          </p>
        </div>
        {unavailable && !revoked && (
          <Button
            type="button"
            variant="ghost"
            disabled={syncing}
            className="h-11 w-[95px] cursor-pointer gap-[5px] rounded-full border-0 bg-card px-2 text-xs/4 text-foreground hover:bg-muted"
            onClick={onRetry}
          >
            <RotateCw
              aria-hidden="true"
              className={cn(
                "size-3.5 text-[#5c584e]",
                syncing && "animate-spin motion-reduce:animate-none",
              )}
            />
            Reintentar
          </Button>
        )}
        {(!unavailable || revoked) && (
          <span
            className={cn(
              "inline-flex h-6.5 shrink-0 items-center gap-1.5 rounded-full px-2.25 text-[11px]/[14px] font-semibold",
              revoked
                ? "bg-secondary text-secondary-foreground"
                : "bg-success text-success-foreground",
            )}
          >
            <span
              className={cn(
                "grid size-3.5 place-items-center rounded-full text-white",
                revoked ? "bg-[#5c584e]" : "bg-success-foreground",
              )}
            >
              <Icon aria-hidden="true" className="size-2.5" />
            </span>
            {revoked ? "Revocado" : "Vinculado"}
          </span>
        )}
        {!revoked &&
          (compact ? (
            <Button
              {...menuButton.props}
              aria-haspopup="dialog"
              onClick={(event) => onOptions(event.currentTarget)}
            >
              <Ellipsis
                aria-hidden="true"
                className="size-[18px] text-[#5c584e]"
              />
            </Button>
          ) : (
            <Popover open={popoverOpen} onOpenChange={setPopoverOpen}>
              <PopoverTrigger render={menuButton}>
                <Ellipsis
                  aria-hidden="true"
                  className="size-[18px] text-[#5c584e]"
                />
              </PopoverTrigger>
              <PopoverContent
                align="end"
                sideOffset={2}
                className="w-49 gap-0 rounded-[14px] bg-card p-1.5 shadow-floating-panel ring-0 motion-reduce:animate-none"
              >
                <PopoverTitle className="sr-only">
                  Opciones de {provider.name}
                </PopoverTitle>
                <Button
                  type="button"
                  variant="ghost"
                  className={walletRevokeAction}
                  onClick={() => {
                    setPopoverOpen(false);
                    onRevoke(options.current);
                  }}
                >
                  <ShieldX aria-hidden="true" className="size-4" />
                  Revocar acceso
                </Button>
              </PopoverContent>
            </Popover>
          ))}
      </header>
      {revoked ? (
        <div className="rounded-[12px] bg-muted px-3 py-2">
          <p className="text-[13px]/[17px] text-muted-foreground">
            Interwallets ya no puede consultar tus cuentas de {provider.name}.
          </p>
          <Button
            type="button"
            variant="ghost"
            className="mt-1 h-11 cursor-pointer justify-start gap-1 rounded-full border-0 px-0 text-xs font-semibold text-link hover:text-link hover:underline"
            onClick={(event) => onReactivate(event.currentTarget)}
          >
            <ShieldCheck aria-hidden="true" className="size-3.5" />
            Reactivar acceso
          </Button>
        </div>
      ) : (
        provider.accounts
          .filter(({ id }) => connection.accounts.includes(id))
          .map((account) => (
            <div
              key={account.id}
              className="rounded-[12px] bg-muted px-3 pt-2.5 pb-1"
            >
              <div className="flex min-h-[37px] items-start justify-between gap-2">
                <div className="min-w-0">
                  <h3 className="text-[15px]/[19px] font-semibold">
                    {account.name}
                  </h3>
                  <p className="mt-0.5 text-xs/4 text-muted-foreground">
                    Cuenta ···· {account.lastFour}
                  </p>
                </div>
                <div className="self-center text-right">
                  <p className="text-[10px]/[13px] text-muted-foreground">
                    {unavailable
                      ? // [MOCK-DEMO-INACTIVO] antes: `Último saldo en ARS · ${demoSyncTime}`
                        `Último saldo en ARS · ${syncedAt}`
                      : "Saldo en ARS"}
                  </p>
                  <p className="mt-px text-[15px]/[19px] font-medium whitespace-nowrap tabular-nums">
                    <AnimatedBalance
                      // [MOCK-DEMO-INACTIVO] antes: walletAccountBalance(account.id, connection), que
                      // además sumaba Ahorros a la cuenta principal de Junco cuando no se listaba.
                      cents={balances[account.id] ?? 0}
                    />
                  </p>
                </div>
              </div>
              <Link
                href={`/movements?provider=${provider.id}&account=${account.lastFour}`}
                aria-label={`Ver movimientos de ${provider.name} · ${account.name}`}
                className="inline-flex h-11 items-center gap-[3px] rounded-full text-xs/4 font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-ring"
              >
                Ver movimientos{" "}
                <ChevronRight
                  aria-hidden="true"
                  className="size-[13px] text-muted-foreground"
                />
              </Link>
            </div>
          ))
      )}
    </article>
  );
}

const shimmer = "bg-secondary motion-reduce:animate-none";

export function WalletCardSkeleton() {
  return (
    <div
      aria-hidden="true"
      className="flex flex-col gap-[15px] rounded-[18px] bg-card p-4"
    >
      <div className="flex items-center gap-2.5">
        <Skeleton className={cn(shimmer, "size-9 rounded-lg")} />
        <div className="flex flex-1 flex-col gap-2">
          <Skeleton className={cn(shimmer, "h-2.5 w-17 rounded-sm")} />
          <Skeleton className={cn(shimmer, "h-1.5 w-21 rounded-sm")} />
        </div>
        <Skeleton className={cn(shimmer, "h-6 w-19 rounded-full")} />
      </div>
      <div className="flex h-[81px] flex-col justify-between rounded-[14px] bg-muted p-3.5">
        <div className="flex justify-between gap-2">
          <Skeleton className={cn(shimmer, "h-2 w-23 rounded-sm")} />
          <Skeleton className={cn(shimmer, "h-2.5 w-19 rounded-sm")} />
        </div>
        <Skeleton className={cn(shimmer, "h-1.5 w-19 rounded-sm")} />
      </div>
    </div>
  );
}
