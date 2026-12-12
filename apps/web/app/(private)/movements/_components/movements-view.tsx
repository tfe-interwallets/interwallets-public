"use client";

import {
  CircleAlert,
  FunnelX,
  RefreshCw,
  SearchX,
  TriangleAlert,
} from "lucide-react";
import Image from "next/image";
import { useEffect, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import type {
  Movement,
  // [ESCENARIO-DESACTIVADO] Integración 1 — solo lo usaba la prop `scenario`.
  // MovementScenario,
} from "@/lib/movements/demo-movements";
import { getMovements } from "@/lib/movements/get-movements";
import {
  emptyMovementFilters,
  getMovementScope,
  matchMovements,
  movementCoverage,
  type MovementFilters,
} from "@/lib/movements/movement-filters";
import type { MovementView } from "@/lib/movements/query-movements";
import { cn } from "@/lib/utils";
import { PageHeading } from "../../_components/page-heading";
import { MovementDetail } from "./movement-detail";
import { movementRecordDate, movementTime } from "./movement-display";
import { MovementsFilterChips, MovementsFilters } from "./movements-filters";
import { MovementsList } from "./movements-list";
import {
  movementPageSizes,
  MovementsPagination,
  type MovementPageSize,
} from "./movements-pagination";
import { MovementsSearch } from "./movements-search";

const walletList = new Intl.ListFormat("es-AR", { type: "conjunction" });

function historySummary(
  total: number,
  loading: boolean,
  interrupted: boolean,
  partial: boolean,
  narrowed: boolean,
) {
  if (loading) return "Cargando movimientos…";
  if (interrupted) return "Consulta interrumpida";
  if (total === 0) return narrowed ? "0 coincidencias" : "0 movimientos";
  const count = total === 1 ? "1 movimiento" : `${total} movimientos`;
  const available = partial
    ? total === 1
      ? " disponible"
      : " disponibles"
    : "";
  // Integración 3: cada importe muestra su moneda (RF-11). Antes el resumen terminaba en « · Importes en ARS».
  return `${count}${available}`;
}

/** Account and provider of the query string (`?provider=&account=`), resolved once the catalog is known. */
export type MovementScope = { provider?: string; account?: string };

export function MovementsView({
  scope = {},
  // [ESCENARIO-DESACTIVADO] Integración 1 — prop `scenario: MovementScenario` (complete|partial|error|empty).
  // scenario,
  example,
}: {
  // Integración 3: antes `initialFilters`, calculados en el servidor con el catálogo fijo. Ahora el catálogo llega
  // con la respuesta de query-service, así que el alcance se resuelve al recibirla.
  scope?: MovementScope;
  // scenario: MovementScenario;
  example?: MovementView;
}) {
  const [view, setView] = useState(example);
  const history = view?.history;
  const catalog = view?.catalog ?? [];
  const [failed, setFailed] = useState(false);
  const [retrying, setRetrying] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const [filters, setFilters] = useState<MovementFilters>(() =>
    example
      ? getMovementScope(example.catalog, scope.provider, scope.account)
      : emptyMovementFilters,
  );
  const scopeApplied = useRef(Boolean(example));
  const [query, setQuery] = useState("");
  const [searchExpanded, setSearchExpanded] = useState(false);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<MovementPageSize>(
    movementPageSizes[0],
  );
  const [selection, setSelection] = useState<Movement | null>(null);
  const [detailOpen, setDetailOpen] = useState(false);
  const detailTrigger = useRef<HTMLButtonElement>(null);
  const searchInput = useRef<HTMLInputElement>(null);
  const historyHeading = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    if (example) return;
    const controller = new AbortController();
    // [ESCENARIO-DESACTIVADO] Integración 1 — antes: getMovements(signal, scenario, attempt > 0).
    // `attempt > 0` enviaba `retry=1` para que el mock "recuperara" las billeteras caídas.
    // `attempt` se mantiene: cambiarlo sigue disparando una nueva consulta (botón Reintentar).
    getMovements(controller.signal).then(
      (snapshot) => {
        if (controller.signal.aborted) return;
        setView(snapshot);
        if (!scopeApplied.current) {
          scopeApplied.current = true;
          setFilters(
            getMovementScope(snapshot.catalog, scope.provider, scope.account),
          );
        }
        setFailed(false);
        setRetrying(false);
      },
      () => {
        if (controller.signal.aborted) return;
        setFailed(true);
        setRetrying(false);
      },
    );
    return () => controller.abort();
  }, [attempt, example, scope.provider, scope.account]);

  const loading = !history && !failed;
  const searching = Boolean(query.trim());
  const hasFilters = Boolean(
    filters.date || filters.accounts.length || filters.statuses.length,
  );
  const narrowed = searching || hasFilters;
  const coverage = history && movementCoverage(history, filters, catalog);
  const interrupted = coverage ? coverage.available.length === 0 : failed;
  const partial = Boolean(!interrupted && coverage?.missing.length);
  const matches = history ? matchMovements(history, filters, query) : [];
  const shownPage = Math.min(
    page,
    Math.max(1, Math.ceil(matches.length / pageSize)),
  );
  const offset = (shownPage - 1) * pageSize;
  const visible = matches.slice(offset, offset + pageSize);
  const consultedAt = history && new Date(history.consultedAt);

  function changeFilters(next: MovementFilters) {
    setFilters(next);
    setPage(1);
  }

  function updateQuery(value: string) {
    setQuery(value);
    setPage(1);
  }

  function showDetail(movement: Movement, trigger: HTMLButtonElement) {
    detailTrigger.current = trigger;
    setSelection(movement);
    setDetailOpen(true);
  }

  function retry() {
    setRetrying(true);
    setAttempt((current) => current + 1);
  }

  return (
    <>
      <header className="-mt-0.5 flex flex-col gap-1 md:mt-0 lg:mt-px min-[90rem]:-mt-0.5">
        <PageHeading>Movimientos</PageHeading>
        <p className="text-xs leading-4 text-muted-foreground md:text-sm md:leading-4.5">
          {consultedAt ? (
            <>
              Última consulta el{" "}
              <time dateTime={consultedAt.toISOString()}>
                {movementRecordDate(consultedAt).replace(/ (\d{4})$/, " de $1")}{" "}
                a las {movementTime.format(consultedAt)}
              </time>
            </>
          ) : loading || retrying ? (
            "Consultando tus billeteras"
          ) : (
            "Consulta interrumpida"
          )}
        </p>
      </header>
      <section
        data-movements-history
        className="@container mt-4.5 flex min-w-0 flex-col gap-3 rounded-[1.125rem] bg-card px-3.5 pt-4 pb-3.5 md:mt-6 md:gap-4.5 md:px-4 md:pt-4.5 md:pb-4 lg:mt-7.5 lg:px-6 lg:pt-6.5 lg:pb-6"
      >
        <div
          data-movements-toolbar
          className={cn(
            "flex min-h-11 items-center justify-between gap-2 md:min-h-[42px] lg:min-h-11",
            loading && "max-md:min-h-[39px]",
            searchExpanded &&
              "max-md:relative max-md:flex-col max-md:items-start",
          )}
        >
          <div
            className={cn(
              "flex min-w-0 flex-col gap-1",
              searchExpanded && "max-md:min-h-[39px]",
            )}
          >
            <h2
              ref={historyHeading}
              tabIndex={-1}
              className="text-base/[21px] font-semibold tracking-[-0.0375rem] lg:text-lg/[23px]"
            >
              Historial
            </h2>
            <p
              role="status"
              className="text-[0.6875rem] leading-[14px] text-muted-foreground md:text-[0.8125rem] md:leading-[17px]"
            >
              {historySummary(
                matches.length,
                loading,
                interrupted,
                partial,
                narrowed,
              )}
            </p>
          </div>
          {!loading && (
            <div
              className={cn(
                "ml-auto flex shrink-0 items-center justify-end gap-1.5",
                searchExpanded && "MovementsExpandedControls max-md:w-full",
              )}
            >
              <MovementsSearch
                query={query}
                expanded={searchExpanded}
                inputRef={searchInput}
                onQuery={updateQuery}
                onExpand={setSearchExpanded}
              />
              <MovementsFilters
                value={filters}
                catalog={catalog}
                onChange={changeFilters}
              />
            </div>
          )}
        </div>
        {hasFilters && (
          <MovementsFilterChips
            value={filters}
            catalog={catalog}
            onChange={changeFilters}
          />
        )}
        {loading && <MovementsSkeleton />}
        {(interrupted || partial) && (
          <MovementsNotice
            interrupted={interrupted}
            retrying={retrying}
            missing={coverage?.missing ?? []}
            available={coverage?.available ?? []}
            onRetry={retry}
          />
        )}
        {!loading && !interrupted && matches.length === 0 && (
          <div className="flex min-h-[282px] flex-col items-center justify-center gap-[9px] bg-card px-3.25 py-3.5 text-center">
            <Image
              alt=""
              src={
                narrowed
                  ? "/illustrations/01-file-search.svg"
                  : "/illustrations/02-empty-activity.svg"
              }
              width={176}
              height={176}
              className="size-44 shrink-0 object-contain"
            />
            <p className="text-sm font-semibold">
              {partial
                ? "Sin coincidencias en los datos disponibles"
                : narrowed
                  ? "Sin resultados"
                  : "Sin movimientos"}
            </p>
            <p className="text-[0.8125rem] text-muted-foreground">
              {searching
                ? "Probá con otro concepto o limpiá la búsqueda."
                : hasFilters
                  ? "Probá con otros filtros o limpiá los actuales."
                  : "Cuando haya actividad en tus billeteras, aparecerá acá."}
            </p>
            {searching && (
              <Button
                type="button"
                variant="ghost"
                className="min-h-11 cursor-pointer rounded-full bg-secondary px-2.75 text-[0.8125rem]"
                onClick={() => {
                  updateQuery("");
                  searchInput.current?.focus();
                }}
              >
                <SearchX aria-hidden="true" className="size-3.5" />
                Limpiar búsqueda
              </Button>
            )}
            {!searching && hasFilters && (
              <Button
                type="button"
                variant="ghost"
                className="min-h-11 cursor-pointer rounded-full bg-secondary px-2.75 text-[0.8125rem]"
                onClick={() => changeFilters(emptyMovementFilters)}
              >
                <FunnelX aria-hidden="true" className="size-3.5" />
                Limpiar filtros
              </Button>
            )}
          </div>
        )}
        {visible.length > 0 && (
          <MovementsList
            movements={visible}
            catalog={catalog}
            onDetail={showDetail}
          />
        )}
        {matches.length > movementPageSizes[0] && (
          <MovementsPagination
            page={shownPage}
            pageSize={pageSize}
            total={matches.length}
            onPageChange={setPage}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPage(1);
            }}
          />
        )}
      </section>
      {selection && (
        <MovementDetail
          movement={selection}
          catalog={catalog}
          showAccount={filters.accounts.length === 1 && !filters.wallets.length}
          open={detailOpen}
          onOpenChange={setDetailOpen}
          finalFocus={() =>
            detailTrigger.current?.getClientRects().length
              ? detailTrigger.current
              : historyHeading.current
          }
        />
      )}
    </>
  );
}

function MovementsSkeleton() {
  const bar = "shrink-0 rounded-[4px] bg-secondary motion-reduce:animate-none";
  return (
    <div
      data-movements-skeleton
      aria-hidden="true"
      className="flex flex-col gap-0.5"
    >
      <div className="hidden h-7 items-center justify-between rounded-[5px] bg-muted px-3.5 @min-[38rem]:flex">
        <Skeleton className={cn(bar, "h-1.5 w-[75px]")} />
        <Skeleton className={cn(bar, "h-1.5 w-12")} />
        <Skeleton className={cn(bar, "h-1.5 w-[55px]")} />
      </div>
      {[75, 69, 75].map((width, row) => (
        <div
          key={row}
          className="flex h-11 items-center justify-between px-2.5 @min-[38rem]:h-12"
        >
          <Skeleton className={cn(bar, "h-[7px]")} style={{ width }} />
          <Skeleton
            className={cn(bar, "hidden h-[7px] w-12 @min-[38rem]:block")}
          />
          <Skeleton className={cn(bar, "h-[7px] w-[55px]")} />
        </div>
      ))}
    </div>
  );
}

function MovementsNotice({
  interrupted,
  retrying,
  missing,
  available,
  onRetry,
}: {
  interrupted: boolean;
  retrying: boolean;
  missing: string[];
  available: string[];
  onRetry: () => void;
}) {
  const Icon = retrying ? RefreshCw : interrupted ? CircleAlert : TriangleAlert;
  const missingNames = walletList.format(missing);
  const availableNames = walletList.format(available);
  const content = interrupted
    ? "No recibimos datos de las billeteras. Volvé a intentar la consulta."
    : retrying
      ? `Podés seguir viendo los movimientos de ${availableNames}.`
      : `${missingNames} ${missing.length === 1 ? "no respondió" : "no respondieron"}. Se muestran los movimientos de ${availableNames}.`;

  return (
    <div
      className={cn(
        "flex items-start gap-3 rounded-[14px] p-3 md:items-center md:p-4",
        retrying
          ? "bg-muted text-foreground"
          : interrupted
            ? "bg-destructive-surface text-error-text"
            : "bg-warning text-warning-foreground",
      )}
    >
      <span className="grid size-[41px] shrink-0 place-items-center rounded-[10px] bg-white/40">
        <Icon
          aria-hidden="true"
          className={cn("size-5", retrying && "motion-safe:animate-spin")}
        />
      </span>
      <div className="flex min-w-0 flex-1 flex-wrap items-center justify-between gap-2">
        <div className="min-w-0" role="status">
          <p className="text-[0.9375rem] font-semibold">
            {retrying
              ? interrupted
                ? "Reintentando la consulta"
                : `Consultando ${missingNames}`
              : interrupted
                ? "No se pudo cargar el historial"
                : "Historial parcial"}
          </p>
          <p className="mt-0.5 text-[0.8125rem] leading-[17px]">{content}</p>
        </div>
        <Button
          type="button"
          variant="ghost"
          aria-disabled={retrying}
          className={cn(
            "h-9 gap-1.5 rounded-full px-3 text-[0.8125rem]",
            interrupted && !retrying
              ? "bg-[#e9c2ba] text-[#6e2e29] hover:bg-[#deaaa0]"
              : "bg-black/5 hover:bg-black/10",
          )}
          onClick={() => {
            if (!retrying) onRetry();
          }}
        >
          <RefreshCw aria-hidden="true" className="size-3.5" />
          {retrying ? "Reintentando…" : "Reintentar"}
        </Button>
      </div>
    </div>
  );
}
