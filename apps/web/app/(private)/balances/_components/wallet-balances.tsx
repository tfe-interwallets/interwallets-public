import { Skeleton } from "@/components/ui/skeleton";
import {
  balanceWallets,
  type BalanceSnapshot,
  type BalanceWallet,
} from "@/lib/balances/demo-balances";
import { cn } from "@/lib/utils";
import { AnimatedBalance } from "../../_components/animated-balance";

const walletColor = {
  Sauce: "bg-success",
  Junco: "bg-accent",
  Ceibo: "bg-destructive-surface",
} satisfies Record<BalanceWallet, string>;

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
        {balanceWallets.map((wallet) => {
          const balance = snapshot?.wallets[wallet];

          return (
            <li
              key={wallet}
              className={cn(
                "flex min-h-18.5 items-center justify-between gap-2.5 px-3.75 md:min-h-21 md:px-5.25",
                "lg:min-h-18.75 lg:rounded-lg lg:bg-muted lg:px-3.5 min-[90rem]:min-h-20.25",
              )}
            >
              <div className="flex min-w-0 items-center gap-2.5 lg:gap-3">
                <span
                  aria-hidden="true"
                  className={cn(
                    "grid size-9 shrink-0 place-items-center rounded-lg text-[17px] font-semibold text-secondary-foreground",
                    walletColor[wallet],
                  )}
                >
                  {wallet[0]}
                </span>
                <div className="flex min-w-0 flex-col gap-0.75">
                  <p className="leading-5.25 font-semibold lg:text-[17px] lg:leading-5.5">
                    {wallet}
                  </p>
                  {loading ? (
                    <Skeleton
                      aria-hidden="true"
                      className="h-2 w-15.5 rounded-full bg-secondary motion-reduce:animate-none"
                    />
                  ) : (
                    <p
                      className={cn(
                        "text-xs leading-4 font-medium md:text-[13px] md:leading-4.25",
                        balance === null
                          ? "text-error-text"
                          : "text-muted-foreground",
                      )}
                    >
                      {balance ? (
                        <time dateTime={balance.time}>Hoy, {balance.time}</time>
                      ) : balance === null ? (
                        "Sin respuesta"
                      ) : (
                        "Sin datos"
                      )}
                    </p>
                  )}
                </div>
              </div>
              {loading ? (
                <Skeleton
                  aria-hidden="true"
                  className="h-3.5 w-19 rounded-md bg-secondary motion-reduce:animate-none lg:w-23.5"
                />
              ) : balance ? (
                <p className="shrink-0 text-lg leading-5.75 font-semibold tracking-[-0.55px] whitespace-nowrap tabular-nums lg:text-[22px] lg:leading-7.25">
                  <AnimatedBalance cents={balance.cents} />
                </p>
              ) : (
                <p className="shrink-0 text-[13px] font-semibold text-muted-foreground lg:text-base">
                  Desconocido
                </p>
              )}
            </li>
          );
        })}
      </ul>
    </section>
  );
}
