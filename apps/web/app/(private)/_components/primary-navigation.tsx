"use client";

import { ArrowLeftRight, List, Wallet, WalletCards } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";

const destinations = [
  { href: "/balances", label: "Saldos", icon: WalletCards },
  { href: "/movements", label: "Movimientos", icon: List },
  { href: "/wallets", label: "Billeteras", icon: Wallet },
  { href: "/transfers", label: "Transferencias", icon: ArrowLeftRight },
] as const;

export function PrimaryNavigation({ examplePath }: { examplePath?: string }) {
  const currentPath = usePathname();
  const pathname = examplePath ?? currentPath;

  return (
    <nav
      aria-label="Navegación principal"
      data-guide-target="navigation"
      className="col-span-2 row-start-2 md:justify-self-center"
    >
      <ul className="flex items-center justify-between gap-1 md:gap-2">
        {destinations.map(({ href, label, icon: Icon }) => {
          const current = pathname === href || pathname.startsWith(href + "/");

          return (
            <li key={href}>
              <Link
                href={href}
                aria-current={current ? "page" : undefined}
                className={cn(
                  "flex h-13 min-w-11 flex-col items-center justify-center gap-0.75 rounded-3xl text-[11.5px] font-medium text-muted-foreground min-[23rem]:px-0.75",
                  "transition-colors duration-150 ease-out focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring motion-reduce:transition-none md:h-11 md:flex-row md:gap-1.5 md:rounded-full md:px-2.5 md:text-[13px]",
                  current
                    ? "bg-foreground px-1 font-semibold text-card min-[23rem]:px-4.5 md:px-2.5"
                    : "hover:bg-muted",
                )}
              >
                <Icon aria-hidden="true" className="size-4 shrink-0" />
                {label}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
