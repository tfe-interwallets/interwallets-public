import { CheckCheck, CircleCheck, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

const notifications = [
  {
    href: "/transfers",
    title: "Transferencia completada (Hard Front)",
    description: "Junco acreditó $ 12.500,00 en Ahorros (Hard Front).",
    time: "12:09",
    icon: CircleCheck,
    iconSize: "size-4.25",
    iconStyle: "bg-success text-success-foreground",
    initiallyUnread: true,
  },
  {
    href: "/balances",
    title: "Ceibo no respondió (Hard Front)",
    description: "Su saldo quedó fuera del cálculo (Hard Front).",
    time: "10:45",
    icon: TriangleAlert,
    iconSize: "size-3.75",
    iconStyle: "bg-warning text-warning-foreground",
    initiallyUnread: false,
  },
] as const;

type NotificationListProps = {
  hasUnread: boolean;
  onRead: () => void;
  onClose: () => void;
};

export function NotificationList({
  hasUnread,
  onRead,
  onClose,
}: NotificationListProps) {
  return (
    <div className="space-y-2.25 md:space-y-2">
      <ul className="space-y-2.25 md:space-y-2">
        {notifications.map(
          ({
            href,
            title,
            description,
            time,
            icon: Icon,
            iconSize,
            iconStyle,
            initiallyUnread,
          }) => {
            const unread = initiallyUnread && hasUnread;
            return (
              <li key={href}>
                <Link
                  href={href}
                  onClick={() => {
                    if (unread) onRead();
                    onClose();
                  }}
                  className={cn(
                    "flex items-start gap-2.5 rounded-xl p-3 transition-colors duration-150 ease-out hover:bg-muted focus-visible:outline-2 focus-visible:outline-ring motion-reduce:transition-none",
                    unread && "bg-muted",
                  )}
                >
                  <span
                    className={cn(
                      "grid size-8.5 shrink-0 place-items-center rounded-lg",
                      iconStyle,
                    )}
                  >
                    <Icon aria-hidden="true" className={iconSize} />
                  </span>
                  <span className="flex min-w-0 flex-1 flex-col gap-1.25">
                    <span className="text-sm leading-4.5 font-semibold">
                      {title}
                    </span>
                    <span className="text-[13px] leading-4.25 font-medium text-muted-foreground">
                      {description}
                    </span>
                    <span className="text-[11px] leading-3.5 font-medium text-muted-foreground">
                      Hoy, {time}
                    </span>
                  </span>
                  {unread && (
                    <span className="mt-1 size-2 shrink-0 rounded-full bg-primary">
                      <span className="sr-only">Sin leer</span>
                    </span>
                  )}
                </Link>
              </li>
            );
          },
        )}
      </ul>
      {hasUnread && (
        <Button
          variant="ghost"
          className="h-11 cursor-pointer rounded-full bg-muted px-4 text-[13px] font-semibold transition-colors duration-150 ease-out motion-reduce:transition-none"
          onClick={onRead}
        >
          <CheckCheck aria-hidden="true" /> Marcar como leída
        </Button>
      )}
    </div>
  );
}
