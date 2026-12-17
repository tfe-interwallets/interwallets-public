import { ArrowDown, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Table,
  TableBody,
  TableCaption,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import type { Movement } from "@/lib/movements/demo-movements";
import { argentinaDay } from "@/lib/movements/movement-filters";
import {
  findAccount,
  type AccountCatalog,
} from "@/lib/providers/account-catalog";
import {
  MovementAmount,
  MovementIcon,
  MovementStatus,
  movementDay,
  movementKindLabel,
  movementShortDate,
  movementTime,
} from "./movement-display";

export function MovementsList<T extends Movement>({
  movements,
  catalog,
  onDetail,
  ownTransfers = false,
}: {
  movements: T[];
  /** Providers and accounts used to name the wallet of each movement. */
  catalog: AccountCatalog;
  onDetail: (movement: T, trigger: HTMLButtonElement) => void;
  ownTransfers?: boolean;
}) {
  return (
    <>
      <div className="hidden @min-[38rem]:block">
        <Table className="table-fixed text-xs/4 lg:text-sm/4.5">
          <colgroup>
            <col />
            <col className="w-[72px] lg:w-[151px]" />
            <col className="w-[67px] lg:w-[124px]" />
            <col className="w-[121px] lg:w-[142px]" />
            <col className="w-[110px] lg:w-[160px]" />
            <col className="w-[99px] lg:w-[111px]" />
          </colgroup>
          <TableCaption className="sr-only">
            {ownTransfers
              ? "Historial de transferencias"
              : "Historial de movimientos"}
          </TableCaption>
          <TableHeader className="[&_tr]:border-0">
            <TableRow className="bg-muted hover:bg-muted [&>th]:h-[38px] [&>th]:font-semibold [&>th]:text-muted-foreground lg:[&>th:not([data-amount])]:px-3.5">
              <TableHead scope="col" className="rounded-l-lg text-xs">
                {ownTransfers ? "Transferencia" : "Movimiento"}
              </TableHead>
              <TableHead scope="col" className="text-xs">
                {ownTransfers ? "Origen" : "Billetera"}
              </TableHead>
              <TableHead scope="col" aria-sort="descending" className="text-xs">
                <span className="flex items-center gap-1.5">
                  Fecha
                  <ArrowDown aria-hidden="true" className="size-3" />
                </span>
              </TableHead>
              <TableHead scope="col" className="text-xs">
                Estado
              </TableHead>
              <TableHead
                scope="col"
                data-amount
                className="text-right text-xs lg:pr-px"
              >
                {/* Integración 3: cada importe lleva su moneda; antes «Importe (ARS)». */}
                Importe
              </TableHead>
              <TableHead scope="col" className="rounded-r-lg">
                <span className="sr-only">Acciones</span>
              </TableHead>
            </TableRow>
          </TableHeader>
          {/* 2px gap under the header, drawn with CSS: a spacer <tr aria-hidden> is a row (focusable
              role) and Sonar flags aria-hidden on focusable elements. */}
          <TableBody className="before:block before:h-0.5 before:content-['']">
            {movements.map((movement) => {
              const date = new Date(movement.occurredAt);
              const wallet = findAccount(catalog, movement.account)?.wallet
                .name;
              return (
                <TableRow
                  key={movement.id}
                  data-transfer-reference={
                    ownTransfers ? movement.id : undefined
                  }
                  className="h-[66px] last:h-[65px] motion-reduce:transition-none lg:h-[69px] lg:last:h-[68px] lg:[&>td:not([data-amount])]:px-3.5"
                >
                  <th
                    scope="row"
                    className="px-2 py-2.5 text-left font-semibold lg:px-3.5"
                  >
                    <div className="flex items-center gap-2">
                      <MovementIcon kind={movement.kind} />
                      <div className="min-w-0 wrap-break-word">
                        {movement.title}
                        <span className="block text-xs/4 font-medium text-muted-foreground">
                          {movementKindLabel[movement.kind]}
                        </span>
                      </div>
                    </div>
                  </th>
                  <TableCell className="font-medium wrap-anywhere whitespace-normal">
                    {wallet}
                  </TableCell>
                  <TableCell>
                    <time
                      dateTime={movement.occurredAt}
                      className="block font-medium"
                    >
                      {movementShortDate(date)}
                      <span className="block text-xs/4 text-muted-foreground">
                        {movementTime.format(date)}
                      </span>
                    </time>
                  </TableCell>
                  <TableCell>
                    <MovementStatus status={movement.status} />
                  </TableCell>
                  <TableCell
                    data-amount
                    className="text-right font-semibold lg:pr-px"
                  >
                    <MovementAmount
                      movement={movement}
                      unsigned={ownTransfers}
                    />
                  </TableCell>
                  <TableCell className="text-right">
                    <Button
                      type="button"
                      variant="ghost"
                      aria-haspopup="dialog"
                      className="min-h-11 gap-1 rounded-full px-1 text-xs lg:px-2"
                      onClick={(event) =>
                        onDetail(movement, event.currentTarget)
                      }
                    >
                      Ver detalle
                      <span className="sr-only"> de {movement.title}</span>
                      <ChevronRight aria-hidden="true" className="size-3.5" />
                    </Button>
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </div>
      <ol role="list" className="@min-[38rem]:hidden">
        {movements.map((movement, index) => {
          const date = new Date(movement.occurredAt);
          const wallet = findAccount(catalog, movement.account)?.wallet.name;
          const day = movementDay.format(date);
          const previous = movements[index - 1];
          // Integración 3: day in Buenos Aires, not the first 10 characters (query-service sends UTC `…Z`).
          const dateTime = argentinaDay(movement.occurredAt);
          const startsDay =
            !previous || argentinaDay(previous.occurredAt) !== dateTime;
          return (
            <li
              key={movement.id}
              className="border-b border-[#eeede8] last:border-b-0"
            >
              {startsDay && (
                <time
                  dateTime={dateTime}
                  className="flex min-h-[27px] items-center rounded-[6px] bg-muted px-1 text-xs/4 font-medium text-muted-foreground"
                >
                  {day}
                </time>
              )}
              <button
                type="button"
                aria-haspopup="dialog"
                data-transfer-reference={ownTransfers ? movement.id : undefined}
                className="grid min-h-[63px] w-full cursor-pointer grid-cols-[auto_minmax(0,1fr)_auto_auto] items-center gap-1.5 rounded-lg px-0.5 py-2 text-left hover:bg-muted focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring min-[23rem]:gap-2.5"
                onClick={(event) => onDetail(movement, event.currentTarget)}
              >
                <MovementIcon kind={movement.kind} />
                <span className="min-w-0 text-[0.8125rem]/[1.3] font-semibold wrap-anywhere">
                  <span className="sr-only">Ver detalle de </span>
                  {movement.title}
                  <span className="mt-1 block text-xs/4 font-normal text-muted-foreground">
                    {wallet} · {movementTime.format(date)}
                  </span>
                </span>
                <span className="text-right text-sm/4.5 font-semibold">
                  <MovementAmount movement={movement} unsigned={ownTransfers} />
                  <span className="mt-1 block text-[0.6875rem]/[1.3] font-medium">
                    <MovementStatus
                      status={movement.status}
                      textOnly
                      accentCompleted={ownTransfers}
                    />
                  </span>
                </span>
                <ChevronRight
                  aria-hidden="true"
                  className="size-3.5 text-muted-foreground"
                />
              </button>
            </li>
          );
        })}
      </ol>
    </>
  );
}
