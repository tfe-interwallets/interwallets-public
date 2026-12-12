import { ArrowUpRight, FunnelX, SearchX } from "lucide-react";
import Image from "next/image";
import { useRef, useState, type RefObject } from "react";
import { Button } from "@/components/ui/button";
// [MOCK-DEMO-INACTIVO] Transferencias sigue con el catálogo demo Sauce/Junco/Ceibo hasta que transfer-service sea real.
import { movementWallets } from "@/lib/movements/demo-movements";
import { emptyMovementFilters } from "@/lib/movements/movement-filters";
import {
  matchTransfers,
  type OwnTransfer,
} from "@/lib/transfers/demo-transfers";
import { cn } from "@/lib/utils";
import {
  MovementsFilterChips,
  MovementsFilters,
} from "../../movements/_components/movements-filters";
import { MovementsList } from "../../movements/_components/movements-list";
import {
  movementPageSizes,
  MovementsPagination,
  type MovementPageSize,
} from "../../movements/_components/movements-pagination";
import { MovementsSearch } from "../../movements/_components/movements-search";

export function TransferHistory({
  history,
  heading,
  onDetail,
  onNew,
}: {
  history: OwnTransfer[];
  heading: RefObject<HTMLHeadingElement | null>;
  onDetail: (transfer: OwnTransfer, trigger: HTMLButtonElement) => void;
  onNew: () => void;
}) {
  const [filters, setFilters] = useState(emptyMovementFilters);
  const [query, setQuery] = useState("");
  const [expanded, setExpanded] = useState(false);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<MovementPageSize>(
    movementPageSizes[0],
  );
  const input = useRef<HTMLInputElement>(null);
  const searching = Boolean(query.trim());
  const hasFilters = Boolean(filters.date || filters.statuses.length);
  const matches = matchTransfers(history, filters, query);
  const shownPage = Math.min(
    page,
    Math.max(1, Math.ceil(matches.length / pageSize)),
  );
  const offset = (shownPage - 1) * pageSize;
  const summary =
    matches.length === 1
      ? "1 envío · Importe en ARS"
      : matches.length
        ? `${matches.length} envíos · Importes en ARS`
        : "0 coincidencias";

  if (!history.length) {
    return (
      <section className="flex min-h-[330px] flex-col items-center justify-center gap-4 rounded-[18px] bg-card px-4 py-9 text-center md:min-h-[349px]">
        <Image
          src="/illustrations/07-transfer-money.svg"
          alt=""
          width={176}
          height={176}
          className="size-44 object-contain p-3.5"
        />
        <h2
          ref={heading}
          tabIndex={-1}
          className="text-[19px]/[25px] font-semibold outline-none"
        >
          Todavía no hiciste transferencias
        </h2>
        <Button
          type="button"
          className="h-11 cursor-pointer gap-1.5 rounded-full px-[18px] text-sm font-semibold"
          onClick={onNew}
        >
          <ArrowUpRight aria-hidden="true" className="size-[17px]" /> Nueva
          transferencia
        </Button>
      </section>
    );
  }

  const changeFilters = (value: typeof filters) => {
    setFilters(value);
    setPage(1);
  };
  const changeQuery = (value: string) => {
    setQuery(value);
    setPage(1);
  };
  const clearSearch = () => {
    changeQuery("");
    input.current?.focus();
  };

  return (
    <section className="@container flex min-w-0 flex-col gap-3 rounded-[18px] bg-card px-3.5 pt-4 pb-3.5 md:gap-4.5 md:px-4 md:pt-4.5 md:pb-4 lg:px-6 lg:pt-6.5 lg:pb-6">
      <div
        className={cn(
          "flex min-h-11 items-center justify-between gap-2",
          expanded && "max-md:relative max-md:flex-col max-md:items-start",
        )}
      >
        <div
          className={cn(
            "flex min-w-0 flex-col gap-1",
            expanded && "max-md:min-h-[39px] max-md:w-full max-md:pr-[90px]",
          )}
        >
          <h2
            ref={heading}
            tabIndex={-1}
            className="text-base/[21px] font-semibold tracking-[-0.0375rem] outline-none lg:text-lg/[23px]"
          >
            Historial de transferencias
          </h2>
          <p
            role="status"
            className="text-[11px]/[14px] text-muted-foreground md:text-[13px]/[17px]"
          >
            {summary}
          </p>
        </div>
        <div
          className={cn(
            "ml-auto flex shrink-0 items-center justify-end gap-1.5",
            expanded && "TransfersSearchControls max-md:w-full",
          )}
        >
          <MovementsSearch
            query={query}
            expanded={expanded}
            inputRef={input}
            label="Buscar transferencias"
            placeholder="Buscar por destino o referencia"
            onQuery={changeQuery}
            onExpand={setExpanded}
          />
          <MovementsFilters
            showWallets={false}
            catalog={movementWallets}
            value={filters}
            onChange={changeFilters}
          />
        </div>
      </div>
      {hasFilters && (
        <MovementsFilterChips
          value={filters}
          catalog={movementWallets}
          onChange={changeFilters}
        />
      )}
      {matches.length ? (
        <MovementsList
          ownTransfers
          catalog={movementWallets}
          movements={matches.slice(offset, offset + pageSize)}
          onDetail={onDetail}
        />
      ) : (
        <div className="flex flex-col items-center gap-[9px] px-3.25 pt-4.5 pb-6.5 text-center">
          <div className="grid size-44 shrink-0 place-items-center rounded-2xl bg-muted">
            <Image
              src="/illustrations/01-file-search.svg"
              alt=""
              width={144}
              height={88}
              className="h-[88px] w-36 object-contain"
            />
          </div>
          <p className="text-sm/[18px] font-[650]">Sin resultados</p>
          <p className="text-[0.8125rem]/[17px] font-medium text-muted-foreground">
            {searching
              ? "Probá con otro destino o referencia."
              : "Probá con otros filtros o limpiá los actuales."}
          </p>
          <Button
            type="button"
            variant="ghost"
            className="min-h-11 cursor-pointer rounded-full bg-secondary px-2.75 text-[0.8125rem] font-semibold"
            onClick={
              searching
                ? clearSearch
                : () => changeFilters(emptyMovementFilters)
            }
          >
            {searching ? (
              <SearchX aria-hidden="true" className="size-3.5" />
            ) : (
              <FunnelX aria-hidden="true" className="size-3.5" />
            )}
            {searching ? "Limpiar búsqueda" : "Limpiar filtros"}
          </Button>
        </div>
      )}
      {matches.length > movementPageSizes[0] && (
        <MovementsPagination
          noun="transferencias"
          hideSinglePageNavigation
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
  );
}
