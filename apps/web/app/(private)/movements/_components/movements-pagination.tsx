import { ChevronLeft, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";

export const movementPageSizes = [3, 5, 10] as const;
export type MovementPageSize = (typeof movementPageSizes)[number];

export function MovementsPagination({
  page,
  pageSize,
  total,
  onPageChange,
  onPageSizeChange,
  noun = "movimientos",
  hideSinglePageNavigation = false,
}: {
  page: number;
  pageSize: MovementPageSize;
  total: number;
  onPageChange: (page: number) => void;
  onPageSizeChange: (size: MovementPageSize) => void;
  noun?: "movimientos" | "transferencias";
  hideSinglePageNavigation?: boolean;
}) {
  const pages = Math.ceil(total / pageSize);
  const first = (page - 1) * pageSize + 1;
  const last = Math.min(page * pageSize, total);

  return (
    <div
      data-movements-pagination
      className="flex flex-wrap items-center justify-between gap-x-4 gap-y-0.5 pt-[7px] text-[0.8125rem] md:pt-[9px]"
    >
      <div className="flex min-w-0 flex-1 flex-wrap items-center justify-between gap-2 @min-[38rem]:flex-none @min-[38rem]:justify-start @min-[38rem]:gap-4.5">
        <p
          className="min-w-[52px] font-medium text-muted-foreground"
          role="status"
        >
          {first === last ? first : `${first}–${last}`} de {total}
        </p>
        <Select
          value={pageSize}
          onValueChange={(size) => {
            if (size !== null) onPageSizeChange(size);
          }}
        >
          <SelectTrigger
            aria-label={`${noun === "movimientos" ? "Movimientos" : "Transferencias"} por página`}
            className="h-11 w-33.5 cursor-pointer rounded-full border-none bg-muted px-3 text-[0.8125rem] font-medium hover:bg-secondary aria-expanded:bg-muted md:h-9 aria-expanded:[&_svg]:rotate-180"
            data-size="movement"
          >
            <SelectValue>{pageSize} por página</SelectValue>
          </SelectTrigger>
          <SelectContent
            align="end"
            sideOffset={5}
            alignItemWithTrigger={false}
            className="MovementsPageSize w-37.5 min-w-37.5 rounded-[1.125rem] bg-card p-[5px] shadow-floating-panel ring-0 motion-reduce:animate-none"
          >
            {movementPageSizes.map((size) => (
              <SelectItem
                key={size}
                value={size}
                className="h-10 cursor-pointer rounded-full px-2.75 pr-8 text-[0.8125rem] text-muted-foreground focus:bg-muted focus:text-foreground [&_svg]:size-3"
              >
                {size} {noun}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>
      {(!hideSinglePageNavigation || pages > 1) && (
        <nav
          aria-label={`Páginas de ${noun}`}
          className="flex min-h-11 w-full flex-wrap items-center justify-center gap-0.5 @min-[38rem]:w-auto @min-[38rem]:justify-end @min-[38rem]:gap-[3px]"
        >
          <Button
            type="button"
            variant="ghost"
            className="h-11 cursor-pointer gap-[5px] rounded-full border-0 px-0.5 text-[0.8125rem] text-muted-foreground @min-[17.5rem]:px-1.5 @min-[38rem]:px-2.5"
            disabled={page === 1}
            onClick={() => onPageChange(page - 1)}
          >
            <ChevronLeft aria-hidden="true" className="size-4" />
            Anterior
          </Button>
          <span className="contents">
            {Array.from({ length: pages }, (_, index) => index + 1).map(
              (number) => (
                <Button
                  key={number}
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-current={page === number ? "page" : undefined}
                  aria-label={`Página ${number}`}
                  className="group/page h-11 w-12 cursor-pointer rounded-full border-0 text-sm text-muted-foreground hover:bg-transparent aria-[current=page]:font-semibold aria-[current=page]:text-[#55400b]"
                  onClick={() => onPageChange(number)}
                >
                  <span className="grid h-8 w-full place-items-center rounded-full transition-colors group-hover/page:bg-muted group-aria-[current=page]/page:bg-[#fbedbe] motion-reduce:transition-none">
                    {number}
                  </span>
                </Button>
              ),
            )}
          </span>
          <Button
            type="button"
            variant="ghost"
            className="h-11 cursor-pointer gap-[5px] rounded-full border-0 px-0.5 text-[0.8125rem] text-muted-foreground @min-[17.5rem]:px-1.5 @min-[38rem]:px-2.5"
            disabled={page === pages}
            onClick={() => onPageChange(page + 1)}
          >
            Siguiente
            <ChevronRight aria-hidden="true" className="size-4" />
          </Button>
        </nav>
      )}
    </div>
  );
}
