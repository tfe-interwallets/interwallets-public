import {
  ArrowDownLeft,
  ArrowLeftRight,
  ArrowUpRight,
  Check,
  CircleX,
  Clock3,
  X,
} from "lucide-react";
import { formatMoney } from "@/lib/money";
import {
  movementStatuses,
  type Movement,
} from "@/lib/movements/demo-movements";
import { cn } from "@/lib/utils";

const argentina = "America/Argentina/Buenos_Aires";
// Integración 3: each amount is formatted with its own currency (RF-11); see formatMoney in lib/money.ts.
// [MOCK-DEMO-INACTIVO] Integración 1 — antes todo se formateaba en ARS:
// const amount = new Intl.NumberFormat("es-AR", { style: "currency", currency: "ARS", minimumFractionDigits: 2 });

export const movementTime = new Intl.DateTimeFormat("es-AR", {
  timeZone: argentina,
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});

const shortDate = new Intl.DateTimeFormat("es-AR", {
  timeZone: argentina,
  day: "2-digit",
  month: "short",
});

export function movementShortDate(date: Date) {
  return shortDate
    .formatToParts(date)
    .filter(({ type }) => type !== "literal")
    .map(({ value }) => value)
    .join(" ");
}

export const movementDay = new Intl.DateTimeFormat("es-AR", {
  timeZone: argentina,
  day: "numeric",
  month: "long",
});

export const movementFullDate = new Intl.DateTimeFormat("es-AR", {
  timeZone: argentina,
  day: "numeric",
  month: "short",
  year: "numeric",
});

export const movementKindLabel = {
  received: "Ingreso",
  credit: "Acreditación",
  debit: "Débito",
  service: "Pago de servicio",
  transfer: "Entre billeteras",
} satisfies Record<Movement["kind"], string>;

export function movementRecordDate(date: Date) {
  return movementFullDate
    .formatToParts(date)
    .filter(({ type }) => type !== "literal")
    .map(({ value }) => value)
    .join(" ");
}

export function MovementAmount({
  movement,
  accent = true,
  unsigned = false,
}: {
  movement: Movement;
  accent?: boolean;
  unsigned?: boolean;
}) {
  const completed = movement.status === "completed";
  const sign =
    !unsigned && completed && movement.cents !== 0
      ? movement.cents < 0
        ? "− "
        : "+ "
      : "";
  return (
    <span
      className={cn(
        "whitespace-nowrap tabular-nums",
        !unsigned &&
          accent &&
          completed &&
          movement.cents > 0 &&
          "text-success-foreground",
      )}
    >
      {sign}
      {formatMoney(Math.abs(movement.cents), movement.currency)}
    </span>
  );
}

export function MovementIcon({ kind }: { kind: Movement["kind"] }) {
  const incoming = kind === "received" || kind === "credit";
  const Icon = incoming
    ? ArrowDownLeft
    : kind === "transfer"
      ? ArrowLeftRight
      : ArrowUpRight;
  return (
    <span
      className={cn(
        "grid size-[30px] shrink-0 place-items-center rounded-[8px]",
        incoming
          ? "bg-[#e5f0e8] text-success-foreground"
          : "bg-secondary text-muted-foreground @min-[38rem]:bg-[#f4f2ed]",
      )}
    >
      <Icon aria-hidden="true" className="size-[15px]" />
    </span>
  );
}

export function MovementStatus({
  status,
  textOnly = false,
  detail = false,
  label = movementStatuses[status],
  accentCompleted = false,
}: {
  status: Movement["status"];
  textOnly?: boolean;
  detail?: boolean;
  label?: string;
  accentCompleted?: boolean;
}) {
  const completed = status === "completed";
  const rejected = status === "rejected";
  if (textOnly) {
    return (
      <span
        className={
          completed
            ? accentCompleted
              ? "text-success-foreground"
              : "text-[#5c584e]"
            : rejected
              ? "text-destructive"
              : "text-[#694e0b]"
        }
      >
        {label}
      </span>
    );
  }
  const Icon = completed ? Check : rejected ? (detail ? CircleX : X) : Clock3;
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-full px-2.25 py-[5px] text-xs/4 whitespace-nowrap",
        detail ? "gap-1 font-[650]" : "gap-1.5 font-semibold",
        completed
          ? "bg-success text-success-foreground"
          : rejected
            ? "bg-destructive-surface text-destructive"
            : "bg-warning text-[#694e0b]",
      )}
    >
      {detail ? (
        <Icon aria-hidden="true" className="size-3" />
      ) : (
        <span
          className={cn(
            "grid size-3.5 shrink-0 place-items-center rounded-full text-white",
            completed
              ? "bg-success-foreground"
              : rejected
                ? "bg-destructive"
                : "bg-[#805a14]",
          )}
        >
          <Icon aria-hidden="true" className="size-2.5" />
        </span>
      )}
      {label}
    </span>
  );
}
