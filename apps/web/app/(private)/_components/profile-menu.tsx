"use client";

import { ChevronDown, LogOut, Rocket, UserRound } from "lucide-react";
import dynamic from "next/dynamic";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Kbd, KbdGroup } from "@/components/ui/kbd";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { signOut } from "@/lib/access/sign-out";
import { consumeQuickGuideAutoStart } from "@/lib/access/quick-guide-preference";
import { cn } from "@/lib/utils";
import { AccountAvatar } from "./account-avatar";

const enabledItemStyle = cn(
  "h-11 cursor-pointer gap-2 rounded-xl px-2.5 transition-colors duration-150 ease-out motion-reduce:transition-none",
  "hover:bg-muted focus:bg-muted focus:text-foreground not-data-[variant=destructive]:focus:**:text-foreground focus-visible:outline-2 focus-visible:outline-ring focus-visible:outline-solid data-highlighted:bg-muted",
);

const QuickGuide = dynamic(() => import("./quick-guide/quick-guide"));

const profileTriggerStyle =
  "size-11 gap-1.75 rounded-full p-0 md:w-36 md:justify-between md:pr-2.5 md:pl-1.75";

function ProfileTriggerContent() {
  return (
    <>
      <AccountAvatar />
      <span className="hidden text-xs font-semibold md:inline">
        Lucía Torres
      </span>
      <ChevronDown
        aria-hidden="true"
        className="hidden size-3.25 text-muted-foreground md:block"
      />
    </>
  );
}

export function ProfilePreview() {
  return (
    <div
      className={cn(
        "inline-flex items-center justify-center bg-muted",
        profileTriggerStyle,
      )}
    >
      <ProfileTriggerContent />
    </div>
  );
}

export function ProfileMenu() {
  const trigger = useRef<HTMLButtonElement>(null);
  const restoreFocus = useRef<HTMLElement | null>(null);
  const [menuOpen, setMenuOpen] = useState(false);
  const [guideOpen, setGuideOpen] = useState(false);
  const [mac, setMac] = useState(false);
  const pathname = usePathname();
  const isProfile = pathname === "/profile";

  const startGuide = useCallback(
    (fromMenu: boolean) => {
      if (guideOpen) return;
      restoreFocus.current =
        fromMenu || menuOpen || !(document.activeElement instanceof HTMLElement)
          ? trigger.current
          : document.activeElement;
      setMenuOpen(false);
      setGuideOpen(true);
    },
    [guideOpen, menuOpen],
  );

  const closeGuide = useCallback(() => {
    setGuideOpen(false);
    requestAnimationFrame(() => {
      const target = restoreFocus.current;
      if (target?.isConnected && target !== document.body) {
        target.focus({ preventScroll: true });
      } else {
        trigger.current?.focus({ preventScroll: true });
      }
    });
  }, []);

  useEffect(() => {
    const frame = requestAnimationFrame(() => {
      if (consumeQuickGuideAutoStart()) startGuide(false);
    });
    return () => cancelAnimationFrame(frame);
  }, [startGuide]);

  useEffect(() => {
    function onShortcut(event: KeyboardEvent) {
      if (
        event.altKey &&
        event.shiftKey &&
        !event.ctrlKey &&
        !event.metaKey &&
        !event.isComposing &&
        (event.key.toLowerCase() === "g" || event.code === "KeyG")
      ) {
        event.preventDefault();
        if (!event.repeat) startGuide(false);
      }
    }
    window.addEventListener("keydown", onShortcut);
    return () => window.removeEventListener("keydown", onShortcut);
  }, [startGuide]);

  return (
    <>
      <DropdownMenu
        key={pathname}
        open={menuOpen}
        onOpenChange={(open) => {
          if (open) setMac(/Mac|iPhone|iPad/i.test(navigator.platform));
          setMenuOpen(open);
        }}
      >
        <DropdownMenuTrigger
          ref={trigger}
          render={<Button variant="ghost" />}
          aria-label="Menú de perfil de Lucía Torres"
          className={cn(
            profileTriggerStyle,
            "cursor-pointer bg-muted transition-colors duration-150 ease-out [-webkit-tap-highlight-color:transparent] aria-expanded:bg-accent aria-expanded:hover:bg-accent motion-reduce:transition-none",
            isProfile && "bg-accent",
          )}
        >
          <ProfileTriggerContent />
        </DropdownMenuTrigger>
        <DropdownMenuContent
          align="end"
          alignOffset={() => {
            const button = trigger.current;
            const header = button?.closest("header");
            return button && header
              ? button.getBoundingClientRect().right -
                  header.getBoundingClientRect().right
              : 0;
          }}
          sideOffset={() =>
            window.matchMedia("(width >= 64rem)").matches ? 9 : 8
          }
          className="w-61 space-y-2 rounded-[16px] bg-card p-2.5 shadow-(shadow:--shadow-floating-panel) ring-0 motion-reduce:animate-none! md:w-66"
        >
          <div className="flex items-center gap-2.5 px-1 pt-1 pb-0.5">
            <AccountAvatar className="size-9" />
            <div className="space-y-0.75">
              <p className="text-sm leading-4.5 font-[650]">Lucía Torres</p>
              <p className="text-xs leading-4 font-medium text-muted-foreground">
                Cuenta de prueba
              </p>
            </div>
          </div>
          <DropdownMenuGroup className="space-y-0.5">
            <DropdownMenuItem
              render={<Link href="/profile" />}
              className={enabledItemStyle}
            >
              <UserRound aria-hidden="true" /> Mi perfil
            </DropdownMenuItem>
            <DropdownMenuItem
              aria-keyshortcuts="Alt+Shift+G"
              onClick={() => startGuide(true)}
              className={cn(
                enabledItemStyle,
                "[&_kbd[data-slot=kbd]]:rounded-[4px] [&_kbd[data-slot=kbd]]:text-[11px]/none [&_kbd[data-slot=kbd]]:text-muted-foreground hover:[&_kbd[data-slot=kbd]]:bg-secondary focus:[&_kbd[data-slot=kbd]]:bg-secondary",
              )}
            >
              <Rocket aria-hidden="true" /> Guía rápida
              <KbdGroup aria-hidden="true" className="ml-auto">
                <Kbd>{mac ? "⌥" : "Alt"}</Kbd>
                <Kbd>Shift</Kbd>
                <Kbd>G</Kbd>
              </KbdGroup>
            </DropdownMenuItem>
          </DropdownMenuGroup>
          <DropdownMenuGroup>
            <DropdownMenuItem
              onClick={() => void signOut()}
              className={enabledItemStyle}
            >
              <LogOut aria-hidden="true" /> Cerrar sesión
            </DropdownMenuItem>
          </DropdownMenuGroup>
        </DropdownMenuContent>
      </DropdownMenu>
      {guideOpen && <QuickGuide onClose={closeGuide} />}
    </>
  );
}
