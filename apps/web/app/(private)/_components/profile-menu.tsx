"use client";

import { ChevronDown, LogOut, Rocket, UserRound } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useRef } from "react";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { signOut } from "@/lib/access/sign-out";
import { cn } from "@/lib/utils";
import { AccountAvatar } from "./account-avatar";

const enabledItemStyle = cn(
  "h-11 cursor-pointer gap-2 rounded-xl px-2.5 transition-colors duration-150 ease-out motion-reduce:transition-none",
  "hover:bg-muted focus:bg-muted focus:text-foreground not-data-[variant=destructive]:focus:**:text-foreground focus-visible:outline-2 focus-visible:outline-ring focus-visible:outline-solid data-highlighted:bg-muted",
);

export function ProfileMenu() {
  const trigger = useRef<HTMLButtonElement>(null);
  const pathname = usePathname();
  const isProfile = pathname === "/profile";
  return (
    <DropdownMenu key={pathname}>
      <DropdownMenuTrigger
        ref={trigger}
        render={<Button variant="ghost" />}
        aria-label="Menú de perfil de Lucía Torres"
        className={cn(
          "size-11 cursor-pointer gap-1.75 rounded-full bg-muted p-0 transition-colors duration-150 ease-out [-webkit-tap-highlight-color:transparent] aria-expanded:bg-accent aria-expanded:hover:bg-accent motion-reduce:transition-none md:w-36 md:justify-between md:pr-2.5 md:pl-1.75",
          isProfile && "bg-accent",
        )}
      >
        <AccountAvatar />
        <span className="hidden text-xs font-semibold md:inline">
          Lucía Torres
        </span>
        <ChevronDown
          aria-hidden="true"
          className="hidden size-3.25 text-muted-foreground md:block"
        />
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
          <DropdownMenuItem disabled className="h-11 gap-2 rounded-xl px-2.5">
            <Rocket aria-hidden="true" /> Guía rápida{" "}
            <span className="ml-auto text-xs">Próximamente</span>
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
  );
}
