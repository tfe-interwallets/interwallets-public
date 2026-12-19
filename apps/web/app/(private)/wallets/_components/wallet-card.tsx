import {
  Check,
  ChevronRight,
  Clock,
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
// [MOCK-DEMO-INACTIVO] Integración 1 — demo catalog (Sauce/Junco/Ceibo) and the WalletSnapshot of the consent mock:
// import {
//   demoSyncTime,
//   walletAccountBalance,
//   type WalletConnection,
//   type WalletProvider,
//   type WalletSnapshot,
// } from "@/lib/wallets/demo-wallets";
import { formatInstant } from "@/lib/balances/types";
import { balanceTypeLabels } from "@/lib/money";
import { lastFour } from "@/lib/providers/account-catalog";
import { providerColor, providerInitial } from "@/lib/providers/provider-style";
import { cn } from "@/lib/utils";
import {
  accountBalance,
  type ConsentProvider,
  type WalletView,
} from "@/lib/wallets/types";
import { AnimatedBalance } from "../../_components/animated-balance";

// [MOCK-DEMO-INACTIVO] Integración 1 — fixed colours of the demo catalog; now lib/providers/provider-style.ts.
// const providerColor = {
//   sauce: "bg-success",
//   junco: "bg-accent",
//   ceibo: "bg-destructive-surface",
// };

/** Name and colour of a provider: the name comes from the backend, the colour from the front configuration. */
export function WalletAvatar({
  provider,
}: {
  provider: { id: string; name: string };
}) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        "grid size-9 shrink-0 place-items-center rounded-lg text-[17px]/[22px] font-semibold text-[#33312b]",
        providerColor(provider.id),
      )}
    >
      {providerInitial(provider.name)}
    </span>
  );
}

const card =
  "flex min-w-0 flex-col gap-1.5 rounded-[18px] bg-card px-3 pt-2.5 pb-2 md:gap-3 md:px-3.5 md:pt-4 md:pb-3.5 lg:px-4.5 lg:pt-5 lg:pb-4.5";

export const walletRevokeAction =
  "h-11 w-full cursor-pointer justify-start gap-2.5 rounded-[10px] border-0 px-3 font-medium text-error-text hover:bg-destructive-surface hover:text-error-text";

export function WalletCard({
  provider,
  view,
  unavailable,
  syncing,
  compact,
  onOptions,
  onRevoke,
  onRelink,
  onRetry,
}: {
  /** The provider with the user's link status, from consent-service. */
  provider: ConsentProvider;
  /** Whole screen data: the balances of query-service are joined by `accountId`. */
  view: WalletView;
  unavailable: boolean;
  syncing: boolean;
  compact: boolean;
  onOptions: (trigger: HTMLButtonElement) => void;
  onRevoke: (trigger: HTMLButtonElement | null) => void;
  /** «Vincular de nuevo» (revoked) or «Renovar» (expired). */
  onRelink: (trigger: HTMLButtonElement) => void;
  onRetry: () => void;
}) {
  const revoked = provider.status === "revoked";
  const expired = provider.status === "expired";
  const inactive = revoked || expired;
  const options = useRef<HTMLButtonElement>(null);
  const [popoverOpen, setPopoverOpen] = useState(false);
  const Icon = revoked ? Minus : expired ? Clock : Check;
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
          inactive ? "min-h-[39px] lg:min-h-[41px]" : "min-h-11",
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
              inactive ? "lg:mt-1" : unavailable ? "mt-1" : "md:mt-1",
              unavailable && !inactive && "text-warning-foreground",
            )}
          >
            {revoked
              ? "Permiso retirado"
              : expired
                ? "Permiso vencido"
                : syncing
                  ? "Consultando…"
                  : unavailable
                    ? "Sin respuesta"
                    : provider.expiresAt
                      ? // [MOCK-DEMO-INACTIVO] antes: `Sincronizado a las ${demoSyncTime}` (hora fija del mock)
                        `Permiso hasta ${formatInstant(provider.expiresAt)}`
                      : "Permiso activo"}
          </p>
        </div>
        {unavailable && !inactive && (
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
        {(!unavailable || inactive) && (
          <span
            className={cn(
              "inline-flex h-6.5 shrink-0 items-center gap-1.5 rounded-full px-2.25 text-[11px]/[14px] font-semibold",
              revoked
                ? "bg-secondary text-secondary-foreground"
                : expired
                  ? "bg-warning text-warning-foreground"
                  : "bg-success text-success-foreground",
            )}
          >
            <span
              className={cn(
                "grid size-3.5 place-items-center rounded-full text-white",
                revoked
                  ? "bg-[#5c584e]"
                  : expired
                    ? "bg-warning-foreground"
                    : "bg-success-foreground",
              )}
            >
              <Icon aria-hidden="true" className="size-2.5" />
            </span>
            {revoked ? "Revocado" : expired ? "Vencido" : "Vinculado"}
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
      {!inactive && provider.supportsTransfers && provider.scope === "READ" && (
        <Button
          type="button"
          variant="link"
          className="h-auto p-0 text-xs"
          onClick={(event) => onRelink(event.currentTarget)}
        >
          Ampliar permiso
        </Button>
      )}
      {!inactive &&
        provider.supportsTransfers &&
        provider.scope === "TRANSFER" && (
          <span className="text-xs">Transferencias habilitadas</span>
        )}

      {inactive ? (
        <div className="rounded-[12px] bg-muted px-3 py-2">
          <p className="text-[13px]/[17px] text-muted-foreground">
            {revoked
              ? `Interwallets ya no puede consultar tus cuentas de ${provider.name}.`
              : `Venció tu permiso: Interwallets no consulta tus cuentas de ${provider.name} hasta que lo renueves.`}
          </p>
          <Button
            type="button"
            variant="ghost"
            className="mt-1 h-11 cursor-pointer justify-start gap-1 rounded-full border-0 px-0 text-xs font-semibold text-link hover:text-link hover:underline"
            onClick={(event) => onRelink(event.currentTarget)}
          >
            <ShieldCheck aria-hidden="true" className="size-3.5" />
            {/* [MOCK-DEMO-INACTIVO] antes: «Reactivar acceso» */}
            {revoked ? "Vincular de nuevo" : "Renovar permiso"}
          </Button>
        </div>
      ) : (
        provider.accounts.map((account) => (
          <WalletAccount
            key={account.id}
            provider={provider}
            account={account}
            balance={accountBalance(view, account.id)}
            unavailable={unavailable}
          />
        ))
      )}
    </article>
  );
}

function WalletAccount({
  provider,
  account,
  balance,
  unavailable,
}: {
  provider: ConsentProvider;
  account: ConsentProvider["accounts"][number];
  balance: ReturnType<typeof accountBalance>;
  unavailable: boolean;
}) {
  const last4 = lastFour(account.maskedRef);
  const name = `Cuenta en ${account.currency}`;
  const known = !unavailable && balance?.cents != null;
  const label = balance?.balanceType
    ? `${balanceTypeLabels[balance.balanceType]} en ${account.currency}`
    : `Saldo en ${account.currency}`;
  return (
    <div className="rounded-[12px] bg-muted px-3 pt-2.5 pb-1">
      <div className="flex min-h-[37px] items-start justify-between gap-2">
        <div className="min-w-0">
          <h3 className="text-[15px]/[19px] font-semibold">{name}</h3>
          <p className="mt-0.5 text-xs/4 text-muted-foreground">
            Cuenta ···· {last4}
          </p>
        </div>
        <div className="self-center text-right">
          <p className="text-[10px]/[13px] text-muted-foreground">
            {/* [MOCK-DEMO-INACTIVO] antes: «Saldo en ARS» / «Último saldo en ARS · {demoSyncTime}» */}
            {label}
            {balance?.stale && known && " · Dato antiguo"}
          </p>
          {known ? (
            <p
              className="mt-px text-[15px]/[19px] font-medium whitespace-nowrap tabular-nums"
              title={
                balance?.updatedAt
                  ? `Actualizado: ${formatInstant(balance.updatedAt)}`
                  : undefined
              }
            >
              <AnimatedBalance
                // [MOCK-DEMO-INACTIVO] antes: walletAccountBalance(account.id, connection), que
                // además sumaba Ahorros a la cuenta principal de Junco cuando no se listaba.
                cents={balance?.cents ?? 0}
                currency={account.currency}
              />
            </p>
          ) : (
            // Unknown amount (provider down or query without data): never shown as zero (RF-18).
            <p className="mt-px text-[13px]/[19px] font-semibold text-muted-foreground">
              Desconocido
            </p>
          )}
        </div>
      </div>
      <Link
        href={`/movements?provider=${encodeURIComponent(provider.id)}&account=${last4}`}
        aria-label={`Ver movimientos de ${provider.name} · ${name}`}
        className="inline-flex h-11 items-center gap-[3px] rounded-full text-xs/4 font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-ring"
      >
        Ver movimientos{" "}
        <ChevronRight
          aria-hidden="true"
          className="size-[13px] text-muted-foreground"
        />
      </Link>
    </div>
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
