"use client";

import { Ellipsis, RefreshCw, Unplug } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import type { WalletAccount } from "../types";
import { ProviderMark } from "./provider-mark";

export function WalletCard({
  account,
  busy,
  onAction,
}: {
  account: WalletAccount;
  busy: boolean;
  onAction: (
    operation: "revoke" | "reauthorize",
    account: WalletAccount,
  ) => void;
}) {
  const attention = account.status === "attention";

  return (
    <article className="min-w-0 rounded-2xl bg-card p-4 shadow-floating-panel sm:p-5">
      <div className="flex items-start gap-3">
        <ProviderMark provider={account.provider} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
            <h2 className="font-heading text-base font-semibold">
              {account.providerName}
            </h2>
            <Badge
              className={
                attention
                  ? "bg-warning text-warning-foreground"
                  : "bg-success text-success-foreground"
              }
            >
              {attention ? "Requiere atención" : "Vinculado"}
            </Badge>
          </div>
          <p className="mt-1 text-xs text-muted-foreground">
            Sincronizado hoy a las {account.updatedAt}
          </p>
        </div>
        <DropdownMenu>
          <DropdownMenuTrigger
            render={
              <Button
                variant="ghost"
                size="icon"
                aria-label={`Opciones de ${account.providerName}, ${account.accountName}`}
                disabled={busy}
              />
            }
          >
            <Ellipsis aria-hidden="true" />
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end">
            {attention && (
              <DropdownMenuItem
                onClick={() => onAction("reauthorize", account)}
              >
                <RefreshCw aria-hidden="true" />
                Volver a autorizar
              </DropdownMenuItem>
            )}
            <DropdownMenuItem
              variant="destructive"
              onClick={() => onAction("revoke", account)}
            >
              <Unplug aria-hidden="true" />
              Revocar acceso
            </DropdownMenuItem>
          </DropdownMenuContent>
        </DropdownMenu>
      </div>

      <div className="mt-5 flex flex-col gap-4 border-t border-border pt-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm font-medium">{account.accountName}</p>
          <p className="mt-0.5 text-xs text-muted-foreground">
            Cuenta {account.accountNumber}
          </p>
          <div className="mt-3 flex flex-wrap gap-1.5" aria-label="Permisos">
            {account.capabilities.map((capability) => (
              <span
                key={capability}
                className="rounded-md bg-muted px-2 py-1 text-[11px] text-muted-foreground"
              >
                {capability}
              </span>
            ))}
          </div>
        </div>
        <div className="sm:text-right">
          <p className="text-xs text-muted-foreground">Saldo en Sauce</p>
          <p className="mt-0.5 font-heading text-lg font-semibold tabular-nums">
            {account.balance}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">
            Datos de demostración
          </p>
        </div>
      </div>
    </article>
  );
}
