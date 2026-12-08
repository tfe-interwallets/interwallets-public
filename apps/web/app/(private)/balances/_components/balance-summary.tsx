import {
  Check,
  CircleCheck,
  Clock3,
  Layers,
  RefreshCw,
  TriangleAlert,
} from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Card } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import {
  balanceWallets,
  formatBalance,
  summarizeBalances,
  type BalanceSnapshot,
} from "@/lib/balances/demo-balances";
import { cn } from "@/lib/utils";
import { AnimatedBalance } from "../../_components/animated-balance";

type BalanceSummaryProps = {
  snapshot: BalanceSnapshot | null;
  loading: boolean;
  refreshing: boolean;
  failed: boolean;
  ceiboRecovered: boolean;
};

export function BalanceSummary({
  snapshot,
  loading,
  refreshing,
  failed,
  ceiboRecovered,
}: BalanceSummaryProps) {
  const { included, complete, total } = summarizeBalances(snapshot);

  return (
    <Card
      data-guide-target="balances"
      className={cn(
        "min-w-0 gap-2.5 rounded-[18px] px-4 pt-4.5 pb-4 ring-0",
        "md:gap-3.5 md:px-6 md:pt-6.5 md:pb-6 lg:min-h-83 min-[90rem]:min-h-87.5 min-[90rem]:px-7 min-[90rem]:pt-7.5 min-[90rem]:pb-7",
        loading && "md:max-lg:min-h-75.5",
        snapshot && "lg:justify-between",
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="space-y-1">
          <h2 className="text-base leading-5.25 font-semibold lg:text-lg lg:leading-5.75">
            {refreshing ? "Último saldo disponible" : "Saldo consolidado"}
          </h2>
          <p className="text-xs leading-4 font-medium text-muted-foreground md:text-[13px] md:leading-4.25">
            Pesos argentinos (ARS)
          </p>
        </div>
        {snapshot && (
          <Badge
            variant="outline"
            className={cn(
              "h-6.5 gap-1.25 rounded-full border-0 px-2 font-semibold motion-reduce:transition-none",
              complete
                ? "bg-success text-success-foreground"
                : "bg-warning text-warning-foreground",
            )}
          >
            <span className="grid size-4 place-items-center rounded-full bg-current">
              {complete ? (
                <Check aria-hidden="true" className="size-2.5 text-card" />
              ) : (
                <TriangleAlert
                  aria-hidden="true"
                  className="size-2.5 text-card"
                />
              )}
            </span>
            {complete ? "Completa" : "Parcial"}
          </Badge>
        )}
      </div>
      {loading && (
        <div aria-hidden="true" className="space-y-3">
          <Skeleton className="h-8.5 w-43 rounded-lg bg-secondary motion-reduce:animate-none md:h-11 md:w-53.5" />
          <Skeleton className="h-2.5 w-23.75 rounded-full bg-secondary motion-reduce:animate-none md:w-30" />
        </div>
      )}
      {snapshot && (
        <>
          <p
            className={cn(
              "text-[39px] leading-[1.05] font-semibold tracking-[-1.15px] tabular-nums",
              "max-[23rem]:text-[clamp(1.875rem,10vw,2.4375rem)] md:text-[53px] md:tracking-[-1.7px] lg:text-[52px] min-[90rem]:text-[59px]",
            )}
          >
            <AnimatedBalance cents={total} />
          </p>
          <p className="flex items-center gap-2 text-xs leading-4 font-medium text-muted-foreground md:text-[13px] md:leading-4.25">
            <Layers aria-hidden="true" className="size-4" />
            {included} de {balanceWallets.length} billeteras incluidas
          </p>
        </>
      )}
      {(snapshot || failed) && (
        <BalanceNotice
          snapshot={snapshot}
          complete={complete}
          refreshing={refreshing}
          failed={failed}
          ceiboRecovered={ceiboRecovered}
        />
      )}
      {snapshot && (
        <div className="flex min-h-4.5 flex-wrap items-center justify-between gap-x-2 text-xs leading-4 font-medium text-muted-foreground md:text-[13px] md:leading-4.25">
          <span>Última consulta</span>
          <time
            dateTime={snapshot.time}
            className="flex items-center gap-1.75 md:text-sm md:leading-4.5"
          >
            <Clock3 aria-hidden="true" className="size-3.75" /> Hoy,{" "}
            {snapshot.time}
          </time>
        </div>
      )}
    </Card>
  );
}

function BalanceNotice({
  snapshot,
  complete,
  refreshing,
  failed,
  ceiboRecovered,
}: Omit<BalanceSummaryProps, "loading"> & { complete: boolean }) {
  const ceibo = snapshot?.wallets.Ceibo;
  const notice = failed
    ? {
        icon: TriangleAlert,
        tone: "bg-destructive-surface text-error-text",
        title: "No pudimos consultar los saldos",
        description: "Intentá nuevamente.",
      }
    : refreshing
      ? {
          icon: RefreshCw,
          tone: "bg-muted text-foreground",
          title: "Consultando las billeteras",
          description: `El importe corresponde a la consulta de las ${snapshot?.time}.`,
        }
      : complete && ceibo
        ? {
            icon: CircleCheck,
            tone: "bg-success text-success-foreground",
            title: ceiboRecovered ? "Ceibo respondió" : "Consulta completa",
            description: ceiboRecovered
              ? `Se incorporaron ${formatBalance(ceibo.cents)} al total.`
              : "Las tres billeteras respondieron.",
          }
        : {
            icon: TriangleAlert,
            tone: "bg-warning text-warning-foreground",
            title: "Ceibo no respondió",
            description: "Su saldo quedó fuera del cálculo.",
          };
  const Icon = notice.icon;
  const message = (
    <>
      <AlertTitle
        className={cn(
          "text-[13px] leading-4.25 font-semibold md:text-sm md:leading-4.5",
          !failed &&
            "text-[15px] leading-4.75 font-[650] md:text-[15px] md:leading-4.75",
        )}
      >
        {notice.title}
      </AlertTitle>
      <AlertDescription
        className={cn(
          "text-xs leading-4 text-current md:text-[13px] md:leading-4.25",
          refreshing && "text-muted-foreground",
          !failed && "text-[13px] leading-4.25 font-medium",
          !failed &&
            !refreshing &&
            (complete
              ? "text-success-description"
              : "text-warning-description"),
        )}
      >
        {notice.description}
      </AlertDescription>
    </>
  );

  return (
    <Alert
      role={failed ? "alert" : undefined}
      className={cn(
        "rounded-[11px] border-0",
        failed
          ? "min-h-14 gap-y-0.75 px-2.75 py-2.5 md:min-h-16 md:px-3.5 md:py-3.25"
          : "grid-cols-[auto_minmax(0,1fr)] items-center gap-2.5 p-3 md:p-4",
        notice.tone,
      )}
    >
      {failed ? (
        <>
          <Icon aria-hidden="true" className="size-4" />
          {message}
        </>
      ) : (
        <>
          <span className="grid size-14.5 place-items-center rounded-[10px] bg-white/40 md:size-10.25">
            <Icon
              aria-hidden="true"
              className={cn(
                "size-7.5 md:size-6",
                refreshing && "text-muted-foreground",
              )}
            />
          </span>
          <div className="min-w-0 space-y-1.25">{message}</div>
        </>
      )}
    </Alert>
  );
}
