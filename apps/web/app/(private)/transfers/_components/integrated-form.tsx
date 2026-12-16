"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { centsFromInput, eligible } from "@/lib/transfers/transfer-intent";
import type { Account, TransferDraft } from "@/lib/transfers/types";

export function accountName(account: Account) {
  return [account.providerCode, account.maskedRef, account.currency].join(
    " · ",
  );
}

export function IntegratedForm({
  accounts,
  busy,
  onReview,
}: {
  accounts: Account[];
  busy: boolean;
  onReview: (draft: TransferDraft) => void;
}) {
  const [source, setSource] = useState("");
  const [target, setTarget] = useState("");
  const [amount, setAmount] = useState("");
  const choices = eligible(accounts, source);
  const cents = centsFromInput(amount);
  const input =
    "block min-h-11 w-full rounded-xl border bg-background px-3 text-base";
  return (
    <form
      className="grid gap-5"
      onSubmit={(event) => {
        event.preventDefault();
        if (cents && choices.some((a) => a.id === target))
          onReview({ account: source, destination: target, cents });
      }}
    >
      <label className="grid gap-2">
        Cuenta de origen
        <select
          className={input}
          required
          value={source}
          onChange={(event) => {
            setSource(event.target.value);
            setTarget("");
          }}
        >
          <option value="">Elegí una cuenta</option>
          {accounts.map((a) => (
            <option key={a.id} value={a.id}>
              {accountName(a)}
            </option>
          ))}
        </select>
      </label>
      <label className="grid gap-2">
        Cuenta de destino
        <select
          className={input}
          required
          disabled={!choices.length}
          value={target}
          onChange={(event) => setTarget(event.target.value)}
        >
          <option value="">Elegí otra cuenta de la misma moneda</option>
          {choices.map((a) => (
            <option key={a.id} value={a.id}>
              {accountName(a)}
            </option>
          ))}
        </select>
      </label>
      {source && !choices.length && (
        <p role="status">
          No hay otra cuenta habilitada en{" "}
          {accounts.find((a) => a.id === source)?.currency}. Podés ampliar el
          permiso en Billeteras.
        </p>
      )}
      <label className="grid gap-2">
        Importe
        <input
          className={input}
          required
          inputMode="decimal"
          placeholder="0,00"
          value={amount}
          onChange={(event) => setAmount(event.target.value)}
        />
      </label>
      {amount && !cents && (
        <p role="alert">Ingresá un importe positivo con hasta dos decimales.</p>
      )}
      <Button type="submit" disabled={busy || !target || !cents}>
        Revisar transferencia
      </Button>
    </form>
  );
}
