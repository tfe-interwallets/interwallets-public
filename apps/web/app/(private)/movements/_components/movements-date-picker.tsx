import { addDays, differenceInCalendarDays, format, parseISO } from "date-fns";
import { es } from "date-fns/locale";
import { CircleCheck, CircleX } from "lucide-react";
import { useState } from "react";
import {
  Day,
  DayButton,
  Weekday,
  type DayProps,
  type DayButtonProps,
  type WeekdayProps,
  type DateRange,
} from "react-day-picker";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
// [MOCK-DEMO-INACTIVO] Integración 1 — "hoy" era la fecha fija del demo:
// import { demoMovementsDay } from "@/lib/movements/demo-movements";
import {
  getMovementDateRange,
  today,
  type MovementDateFilter,
} from "@/lib/movements/movement-filters";

// [MOCK-DEMO-INACTIVO] Integración 1 — antes, constantes de módulo con la fecha del demo:
// const demoToday = parseISO(demoMovementsDay);
// const defaultMonth = addDays(demoToday, -1);

function CalendarDateCell({ day, modifiers, children, ...props }: DayProps) {
  const weekday = day.date.getDay();
  const middle = modifiers.range_middle;
  const continuesRight =
    modifiers.range_start && !modifiers.range_end && weekday !== 0;
  const continuesLeft =
    modifiers.range_end && !modifiers.range_start && weekday !== 1;
  const weekEdge = weekday === 0 || weekday === 1;

  return (
    <Day day={day} modifiers={modifiers} {...props}>
      {modifiers.selected && (
        <svg
          aria-hidden="true"
          width="100%"
          height="27"
          className="pointer-events-none absolute inset-0 fill-accent"
        >
          {middle && (
            <rect y=".5" width="100%" height="26" rx={weekEdge ? 13 : 0} />
          )}
          {(continuesRight || continuesLeft || (middle && weekEdge)) && (
            <rect
              x={continuesRight || (middle && weekday === 1) ? "50%" : 0}
              y=".5"
              width="50%"
              height="26"
            />
          )}
          {!middle && (
            <circle cx="50%" cy="13.5" r="13" className="fill-primary" />
          )}
        </svg>
      )}
      {children}
    </Day>
  );
}

function DateCellButton({ children, ...props }: DayButtonProps) {
  return (
    <DayButton {...props}>
      <span className="MovementsCalendar-label">{children}</span>
    </DayButton>
  );
}

function WeekdayHeading({ children, ...props }: WeekdayProps) {
  return (
    <Weekday {...props}>
      <span className="MovementsCalendar-label">{children}</span>
    </Weekday>
  );
}

export function MovementsDatePicker({
  date,
  onDone,
  onCancel,
}: {
  date: MovementDateFilter | null;
  onDone: (date: MovementDateFilter) => void;
  onCancel: () => void;
}) {
  const [range, setRange] = useState<DateRange | undefined>(() => {
    if (!date) return undefined;
    const { from, to } = getMovementDateRange(date);
    return { from: parseISO(from), to: parseISO(to) };
  });
  // Computed per render (not at module load) so a page left open past midnight still uses the real day.
  const currentDay = parseISO(today());
  const [month, setMonth] = useState(range?.from ?? addDays(currentDay, -1));
  const days =
    range?.from && range.to
      ? differenceInCalendarDays(range.to, range.from) + 1
      : 0;
  const complete = days > 0;
  const describe = (day: Date | undefined) =>
    day ? format(day, "d MMM yyyy", { locale: es }) : "Elegí una fecha";

  function pick(day: Date) {
    if (!range?.from || range.to) setRange({ from: day });
    else if (day < range.from) setRange({ from: day, to: range.from });
    else setRange({ from: range.from, to: day });
  }

  return (
    <div className="flex min-w-0 flex-1 flex-col gap-2">
      <div className="flex h-[23px] items-center justify-between gap-2 px-1">
        <h3 className="text-sm leading-[18px] font-semibold">
          Rango de fechas
        </h3>
        <p
          role="status"
          className="MovementsCalendar-status rounded-full bg-secondary px-[7px] py-[3px] text-[0.6875rem] leading-[14px] font-semibold text-muted-foreground"
        >
          {range?.from && range.to
            ? `${days} ${days === 1 ? "día" : "días"}`
            : range?.from
              ? "Elegí el fin"
              : "Elegí el inicio"}
        </p>
      </div>
      <div className="flex min-h-[301px] flex-col gap-1.5 rounded-[12px] bg-muted p-2.5">
        <dl className="grid min-h-[38px] grid-cols-[1fr_1px_1fr] items-center gap-2.5 text-xs">
          <div className="px-[3px]">
            <dt className="text-[0.6875rem] leading-[14px] font-semibold text-muted-foreground">
              Desde
            </dt>
            <dd className="mt-[3px] text-[0.8125rem] leading-[17px] font-semibold">
              <span className={range?.from ? undefined : "text-placeholder"}>
                {describe(range?.from)}
              </span>
            </dd>
          </div>
          <div aria-hidden="true" className="h-[26px] bg-[#eeede8]" />
          <div className="px-[3px]">
            <dt className="text-[0.6875rem] leading-[14px] font-semibold text-muted-foreground">
              Hasta
            </dt>
            <dd className="mt-[3px] text-[0.8125rem] leading-[17px] font-semibold">
              <span
                className={
                  range?.to ? undefined : "font-medium text-placeholder"
                }
              >
                {describe(range?.to)}
              </span>
            </dd>
          </div>
        </dl>
        <hr className="border-[#eeede8]" />
        <Calendar
          mode="range"
          locale={es}
          weekStartsOn={1}
          today={currentDay}
          month={month}
          onMonthChange={setMonth}
          selected={range}
          onSelect={(_, day) => pick(day)}
          fixedWeeks
          components={{
            Day: CalendarDateCell,
            DayButton: DateCellButton,
            Weekday: WeekdayHeading,
          }}
          className="MovementsCalendar w-full bg-transparent! p-0"
          classNames={{
            month: "flex w-full flex-col gap-1.5",
            month_caption: "flex h-[25px] items-center capitalize",
            caption_label: "text-[13px] leading-[17px] font-semibold",
            nav: "absolute top-[0.5px] right-0 z-10 flex gap-1",
            button_previous: "MovementsCalendar-nav",
            button_next: "MovementsCalendar-nav",
            month_grid: "w-full table-fixed",
            weekdays: "grid grid-cols-7",
            weekday:
              "grid h-4 place-items-center text-[10px] leading-[13px] font-semibold text-muted-foreground",
            weeks: "grid gap-[3px] pt-1.5",
            week: "grid h-[27px] grid-cols-7 items-center",
            day: "MovementsCalendar-day",
            day_button: "MovementsCalendar-number",
            outside: "text-placeholder",
            today: "",
            range_start: "MovementsCalendar-start",
            range_middle: "MovementsCalendar-middle",
            range_end: "MovementsCalendar-end",
          }}
          formatters={{
            formatWeekdayName: (day) =>
              format(day, "EEEEEE", { locale: es }).replace(/^./, (letter) =>
                letter.toUpperCase(),
              ),
          }}
        />
      </div>
      <div className="mt-auto flex h-[30px] items-center justify-end gap-2.5 px-[3px]">
        <Button
          type="button"
          variant="ghost"
          size="sm"
          className="h-[30px] cursor-pointer gap-1 rounded-full border-0 px-2.5 text-[11px] font-semibold text-muted-foreground hover:bg-secondary"
          onClick={onCancel}
        >
          <CircleX aria-hidden="true" className="size-3.5" />
          Cancelar
        </Button>
        <Button
          type="button"
          size="sm"
          className="h-[30px] cursor-pointer gap-1 rounded-full border-0 px-2.5 text-xs font-semibold hover:bg-[#ebcb51] disabled:bg-secondary disabled:text-[#817d74] disabled:opacity-100"
          disabled={!complete}
          onClick={() => {
            if (range?.from && range.to) {
              onDone({
                kind: "custom",
                from: format(range.from, "yyyy-MM-dd"),
                to: format(range.to, "yyyy-MM-dd"),
              });
            }
          }}
        >
          <CircleCheck aria-hidden="true" className="size-3.5" />
          Listo
        </Button>
      </div>
    </div>
  );
}
