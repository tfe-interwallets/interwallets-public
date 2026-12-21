import { Skeleton } from "@/components/ui/skeleton";
import {
  formatInstant,
  type AccountBalance,
  type BalanceSnapshot,
} from "@/lib/balances/types";
import { balanceTypeLabels } from "@/lib/money";
import { providerColor, providerInitial } from "@/lib/providers/provider-style";
import { cn } from "@/lib/utils";
import { AnimatedBalance } from "../../_components/animated-balance";

/*
 * Integración 3: the list iterates the providers that query-service returns (opción C: only their colour is fixed,
 * in lib/providers/provider-style.ts). Each account shows its currency, balance type and update instant.
 *
 * [MOCK-DEMO-INACTIVO] Integración 1 — antes iteraba el catálogo fijo `balanceWallets` (Sauce/Junco/Ceibo) con un
 * color por nombre, un único saldo en ARS por billetera y la hora «Hoy, HH:mm» de la consulta.
 */

const skeletonRows = 2;

export function WalletBalances({
  snapshot,
  loading,
}: {
  snapshot: BalanceSnapshot | null;
  loading: boolean;
}) {
  return (
    <section
      aria-labelledby="wallet-balances-heading"
      className={cn(
        "flex min-w-0 flex-col gap-2 pt-1 md:gap-2.5",
        "lg:rounded-[18px] lg:bg-card lg:px-6 lg:pt-6.5 lg:pb-6",
      )}
    >
      <h2
        id="wallet-balances-heading"
        className="text-base leading-5.25 font-semibold tracking-[-0.42px] lg:text-lg lg:leading-5.75"
      >
        Saldo por billetera
      </h2>
      <ul className="overflow-hidden rounded-[18px] bg-card lg:space-y-3 lg:overflow-visible lg:rounded-none">
        {loading &&
          Array.from({ length: skeletonRows }, (_, index) => (
            <li
              key={index}
              aria-hidden="true"
              className="flex min-h-18.5 items-center justify-between gap-2.5 px-3.75 md:min-h-21 md:px-5.25 lg:min-h-18.75 lg:rounded-lg lg:bg-muted lg:px-3.5"
            >
              <div className="flex items-center gap-2.5">
                <Skeleton className="size-9 rounded-lg bg-secondary motion-reduce:animate-none" />
                <Skeleton className="h-2 w-15.5 rounded-full bg-secondary motion-reduce:animate-none" />
              </div>
              <Skeleton className="h-3.5 w-19 rounded-md bg-secondary motion-reduce:animate-none lg:w-23.5" />
            </li>
          ))}
        {!loading && snapshot?.providers.length === 0 && (
          <li className="px-3.75 py-5 text-[13px] text-muted-foreground md:px-5.25 lg:px-0">
            No tenés billeteras vinculadas. Vinculá una desde Billeteras.
          </li>
        )}
        {!loading &&
          snapshot?.providers.map((provider) => {
            const unavailable = provider.status !== "ok";
            return (
              <li
                key={provider.providerId}
                className={cn(
                  "flex flex-col gap-1 px-3.75 py-3 md:px-5.25",
                  "lg:rounded-lg lg:bg-muted lg:px-3.5",
                )}
              >
                <div className="flex min-w-0 items-center gap-2.5 lg:gap-3">
                  <span
                    aria-hidden="true"
                    className={cn(
                      "grid size-9 shrink-0 place-items-center rounded-lg text-[17px] font-semibold text-secondary-foreground",
                      providerColor(provider.providerId),
                    )}
                  >
                    {providerInitial(provider.name)}
                  </span>
                  <div className="flex min-w-0 flex-col gap-0.75">
                    <p className="leading-5.25 font-semibold lg:text-[17px] lg:leading-5.5">
                      {provider.name}
                    </p>
                    {unavailable && (
                      <p className="text-xs leading-4 font-medium text-error-text md:text-[13px] md:leading-4.25">
                        {provider.reason === "incomplete_response"
                          ? "Respuesta incompleta"
                          : provider.reason === "circuit_open"
                            ? "Consulta pausada temporalmente"
                            : "Sin respuesta"}
                      </p>
                    )}
                  </div>
                </div>
                <ul className="flex flex-col">
                  {provider.accounts.map((account) => (
                    <AccountRow key={account.accountId} account={account} />
                  ))}
                </ul>
              </li>
            );
          })}
      </ul>
    </section>
  );
}

function AccountRow({ account }: { account: AccountBalance }) {
  const known = account.cents !== null;
  return (
    <li className="flex min-h-12 items-center justify-between gap-2.5 pl-11.5 lg:pl-12">
      <div className="flex min-w-0 flex-col gap-0.5">
        <p className="text-[13px] leading-4.25 font-medium">
          Cuenta en {account.currency}
          <span className="text-muted-foreground">
            {" "}
            ···· {account.maskedRef.slice(-4)}
          </span>
        </p>
        <p className="text-xs leading-4 text-muted-foreground">
          {account.balanceType && (
            <>{balanceTypeLabels[account.balanceType]} · </>
          )}
          {account.updatedAt ? (
            <time dateTime={account.updatedAt}>
              {formatInstant(account.updatedAt)}
            </time>
          ) : (
            "Sin datos"
          )}
          {account.stale && (
            <span className="ml-1.5 rounded-full bg-warning px-1.5 py-px text-[11px] font-semibold text-warning-foreground">
              Dato antiguo
            </span>
          )}
        </p>
      </div>
      {known ? (
        <p className="shrink-0 text-lg leading-5.75 font-semibold tracking-[-0.55px] whitespace-nowrap tabular-nums lg:text-[20px] lg:leading-7">
          <AnimatedBalance
            cents={account.cents ?? 0}
            currency={account.currency}
          />
        </p>
      ) : (
        <p className="shrink-0 text-[13px] font-semibold text-muted-foreground lg:text-base">
          Desconocido
        </p>
      )}
    </li>
  );
}
