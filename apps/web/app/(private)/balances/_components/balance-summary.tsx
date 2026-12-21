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
  formatInstant,
  summarizeBalances,
  type BalanceSnapshot,
  type ProviderBalances,
} from "@/lib/balances/types";
import { balanceTypeLabels, currencyName, formatMoney } from "@/lib/money";
import { cn } from "@/lib/utils";
import { AnimatedBalance } from "../../_components/animated-balance";

/*
 * Integración 3: totals per currency and balance type (RF-10); the first one is the headline and the rest go below.
 * The notices name the providers that did or did not answer, whatever they are.
 *
 * [MOCK-DEMO-INACTIVO] Integración 1 — antes: un único total en «Pesos argentinos (ARS)», «N de 3 billeteras» con el
 * catálogo fijo y avisos atados a Ceibo («Ceibo no respondió» / «Ceibo respondió», prop `ceiboRecovered`).
 */

const names = new Intl.ListFormat("es-AR", { type: "conjunction" });

type BalanceSummaryProps = {
  snapshot: BalanceSnapshot | null;
  loading: boolean;
  refreshing: boolean;
  failed: boolean;
  /** Providers that did not answer in the previous query and answered in this one. */
  recovered: ProviderBalances[];
};

export function BalanceSummary({
  snapshot,
  loading,
  refreshing,
  failed,
  recovered,
}: BalanceSummaryProps) {
  const { included, expected, complete, totals, hasStale } =
    summarizeBalances(snapshot);
  const [headline, ...others] = totals;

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
            {headline
              ? `${currencyName(headline.currency)} (${headline.currency}) · ${balanceTypeLabels[headline.balanceType]}${headline.complete ? "" : " · suma parcial"}`
              : hasStale
                ? "Sin saldos actualizados"
                : "Sin saldos conocidos"}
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
            {headline ? (
              <AnimatedBalance
                cents={headline.cents}
                currency={headline.currency}
              />
            ) : (
              "—"
            )}
          </p>
          {others.length > 0 && (
            <ul className="flex flex-col gap-1 text-sm leading-4.5 font-semibold tabular-nums md:text-base">
              {others.map((total) => (
                <li
                  key={`${total.currency}-${total.balanceType}`}
                  className="flex flex-wrap items-baseline justify-between gap-x-2"
                >
                  <span className="text-xs font-medium text-muted-foreground md:text-[13px]">
                    {total.currency} · {balanceTypeLabels[total.balanceType]}
                    {!total.complete && " · parcial"}
                  </span>
                  <span>{formatMoney(total.cents, total.currency)}</span>
                </li>
              ))}
            </ul>
          )}
          <p className="flex items-center gap-2 text-xs leading-4 font-medium text-muted-foreground md:text-[13px] md:leading-4.25">
            <Layers aria-hidden="true" className="size-4" />
            {included} de {expected} billeteras incluidas
          </p>
        </>
      )}
      {(snapshot || failed) && (
        <BalanceNotice
          snapshot={snapshot}
          complete={complete}
          refreshing={refreshing}
          failed={failed}
          recovered={recovered}
        />
      )}
      {snapshot && (
        <div className="flex min-h-4.5 flex-wrap items-center justify-between gap-x-2 text-xs leading-4 font-medium text-muted-foreground md:text-[13px] md:leading-4.25">
          <span>Última consulta</span>
          <time
            dateTime={snapshot.consultedAt}
            className="flex items-center gap-1.75 md:text-sm md:leading-4.5"
          >
            <Clock3 aria-hidden="true" className="size-3.75" />{" "}
            {formatInstant(snapshot.consultedAt)}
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
  recovered,
}: Omit<BalanceSummaryProps, "loading"> & { complete: boolean }) {
  const { unavailable, expected, hasStale } = summarizeBalances(snapshot);
  const incomplete = unavailable.filter(
    (p) => p.reason === "incomplete_response",
  );
  const paused = unavailable.filter((p) => p.reason === "circuit_open");
  const missing = unavailable.filter(
    (p) => p.reason !== "incomplete_response" && p.reason !== "circuit_open",
  );
  const warnings = [
    missing.length &&
      `${names.format(missing.map((p) => p.name))} ${missing.length === 1 ? "no respondió" : "no respondieron"}`,
    paused.length &&
      `Las consultas a ${names.format(paused.map((p) => p.name))} están pausadas temporalmente`,
    incomplete.length &&
      `${names.format(incomplete.map((p) => p.name))} ${incomplete.length === 1 ? "devolvió" : "devolvieron"} información incompleta`,
  ]
    .filter(Boolean)
    .join(". ");
  const back = names.format(recovered.map(({ name }) => name));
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
          description: snapshot
            ? `El importe corresponde a la consulta de ${formatInstant(snapshot.consultedAt)}.`
            : "Consultando…",
        }
      : complete
        ? {
            icon: CircleCheck,
            tone: "bg-success text-success-foreground",
            title: recovered.length
              ? `${back} ${recovered.length === 1 ? "respondió" : "respondieron"}`
              : expected === 0
                ? "Sin billeteras vinculadas"
                : "Consulta completa",
            description: recovered.length
              ? "Sus saldos se incorporaron a los totales."
              : expected === 0
                ? "Vinculá una billetera para ver sus saldos."
                : expected === 1
                  ? "La billetera respondió."
                  : `Las ${expected} billeteras respondieron.`,
          }
        : {
            icon: TriangleAlert,
            tone: "bg-warning text-warning-foreground",
            title: unavailable.length
              ? warnings
              : hasStale
                ? "Hay saldos antiguos"
                : "Saldos incompletos",
            description: hasStale
              ? unavailable.length
                ? "Los saldos antiguos y los desconocidos quedan fuera de los totales."
                : "Los saldos antiguos se muestran por cuenta y quedan fuera de los totales."
              : "Su saldo es desconocido y quedó fuera de los totales, que son parciales.",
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
