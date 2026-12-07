"use client";

import { Bell, X } from "lucide-react";
import { usePathname } from "next/navigation";
import { useRef, useState, useSyncExternalStore } from "react";
import { Button } from "@/components/ui/button";
import {
  Drawer,
  DrawerContent,
  DrawerTitle,
  DrawerTrigger,
} from "@/components/ui/drawer";
import {
  Popover,
  PopoverContent,
  PopoverTitle,
  PopoverTrigger,
} from "@/components/ui/popover";
import { demoNotificationCookie } from "@/lib/access/session";
import { NotificationList } from "./notification-list";

const compactQuery = "(width < 48rem)";

function subscribeToViewport(update: () => void) {
  const media = window.matchMedia(compactQuery);
  media.addEventListener("change", update);
  return () => media.removeEventListener("change", update);
}

export function NotificationMenu({
  initiallyRead,
}: {
  initiallyRead: boolean;
}) {
  const pathname = usePathname();
  const [hasUnread, setHasUnread] = useState(!initiallyRead);

  function markAsRead() {
    document.cookie = demoNotificationCookie + "=read; Path=/; SameSite=Lax";
    setHasUnread(false);
  }

  return (
    <NotificationPanel
      key={pathname}
      hasUnread={hasUnread}
      onRead={markAsRead}
    />
  );
}

function NotificationPanel({
  hasUnread,
  onRead,
}: {
  hasUnread: boolean;
  onRead: () => void;
}) {
  const compact = useSyncExternalStore(
    subscribeToViewport,
    () => window.matchMedia(compactQuery).matches,
    () => false,
  );
  const [open, setOpen] = useState(false);
  const heading = useRef<HTMLHeadingElement>(null);

  function handleRead() {
    onRead();
    heading.current?.focus({ preventScroll: true });
  }

  const trigger = (
    <Button
      variant="ghost"
      size="icon"
      aria-label={hasUnread ? "Notificaciones, 1 sin leer" : "Notificaciones"}
      className="relative size-11 cursor-pointer rounded-full bg-muted transition-colors duration-150 ease-out [-webkit-tap-highlight-color:transparent] aria-expanded:bg-accent aria-expanded:hover:bg-accent motion-reduce:transition-none"
    >
      <Bell aria-hidden="true" className="size-4.75" />
      {hasUnread && (
        <span
          aria-hidden="true"
          className="absolute top-2 left-7 size-2 rounded-full bg-accent-foreground ring-1 ring-muted"
        />
      )}
    </Button>
  );

  const Title = compact ? DrawerTitle : PopoverTitle;
  const content = (
    <>
      <div className="flex items-center gap-2">
        <Title
          ref={heading}
          tabIndex={-1}
          className="text-base font-semibold outline-none"
        >
          Notificaciones
        </Title>
        {hasUnread && (
          <span className="rounded-full bg-accent px-2 py-1 text-[11px] font-semibold text-accent-foreground">
            1 sin leer
          </span>
        )}
        <Button
          aria-label="Cerrar notificaciones"
          variant="ghost"
          size="icon"
          className="ml-auto size-11 cursor-pointer rounded-full transition-colors duration-150 ease-out motion-reduce:transition-none"
          onClick={() => setOpen(false)}
        >
          <X aria-hidden="true" />
        </Button>
      </div>
      <NotificationList
        hasUnread={hasUnread}
        onRead={handleRead}
        onClose={() => setOpen(false)}
      />
    </>
  );

  if (compact) {
    return (
      <Drawer open={open} onOpenChange={setOpen} showSwipeHandle>
        <DrawerTrigger render={trigger} />
        <DrawerContent
          initialFocus={heading}
          overlayClassName="bg-foreground/28 motion-reduce:transition-none supports-backdrop-filter:backdrop-blur-none"
          className="gap-2.25 bg-card px-5 pt-2 pb-6 shadow-mobile-panel data-[swipe-direction=down]:rounded-t-[17px] data-[swipe-direction=down]:border-t-0 motion-reduce:transition-none [&_[data-slot=drawer-content]]:gap-2.25 [&_[data-slot=drawer-content]]:overflow-y-auto [&_[data-slot=drawer-swipe-handle]]:h-3.25 [&_[data-slot=drawer-swipe-handle]]:after:w-8 [&_[data-slot=drawer-swipe-handle]]:after:bg-checkbox-border"
        >
          {content}
        </DrawerContent>
      </Drawer>
    );
  }

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger render={trigger} />
      <PopoverContent
        align="end"
        sideOffset={8}
        initialFocus={heading}
        className="w-88 gap-2 rounded-[18px] bg-card p-4 shadow-(shadow:--shadow-floating-panel) ring-0 motion-reduce:animate-none! lg:w-92"
      >
        {content}
      </PopoverContent>
    </Popover>
  );
}
