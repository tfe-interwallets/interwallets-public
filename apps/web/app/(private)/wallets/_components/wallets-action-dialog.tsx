"use client";

import type { Dispatch, SetStateAction } from "react";
import {
  AlertCircle,
  Check,
  ChevronDown,
  CircleCheck,
  ShieldCheck,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  providers,
  type ProviderId,
  type WalletAccount,
  type WalletOperation,
} from "../types";
import { Spinner } from "@/components/ui/spinner";
import { ProviderMark } from "./provider-mark";
export type WalletsModalState =
  | { kind: "closed" }
  | { kind: "link"; provider: ProviderId | null; consent: boolean }
  | {
      kind: "operation";
      operation: Exclude<WalletOperation, "link">;
      account: WalletAccount;
    };

export type OperationState = "idle" | "pending" | "success" | "error";

type Props = {
  modal: WalletsModalState;
  setModal: Dispatch<SetStateAction<WalletsModalState>>;
  usedProviders: ReadonlySet<ProviderId>;
  operationBusy: boolean;
  operationState: OperationState;
  operationMessage: string;
  onPerform: (
    operation: WalletOperation,
    accountId: string | ProviderId,
  ) => void;
  onDismiss: () => void;
};

export function WalletsActionDialog({
  modal,
  setModal,
  usedProviders,
  operationBusy,
  operationState,
  operationMessage,
  onPerform,
  onDismiss,
}: Props) {
  const selectedProvider = modal.kind === "link" ? modal.provider : null;

  return (
    <Dialog
      open={modal.kind !== "closed"}
      onOpenChange={(open) => {
        if (!open && !operationBusy) onDismiss();
      }}
    >
      <DialogContent className="max-h-[min(90svh,44rem)] overflow-y-auto sm:max-w-md">
        {modal.kind === "link" ? (
          <>
            <DialogHeader>
              <DialogTitle>
                {modal.provider
                  ? "Autorizar a InterWallets"
                  : "Vincular una billetera"}
              </DialogTitle>
              <DialogDescription>
                {modal.provider
                  ? `${providers.find((provider) => provider.id === modal.provider)?.name} compartirá los datos de tus cuentas con InterWallets si das tu permiso.`
                  : "Elegí el proveedor que querés conectar."}
              </DialogDescription>
            </DialogHeader>

            {operationState !== "idle" ? (
              <OperationFeedback
                state={operationState}
                message={operationMessage}
                onRetry={() => {
                  if (selectedProvider) onPerform("link", selectedProvider);
                }}
                onDone={onDismiss}
              />
            ) : modal.provider ? (
              <>
                <div className="rounded-xl bg-muted p-4">
                  <div className="flex gap-3">
                    <ShieldCheck
                      className="mt-0.5 size-5 shrink-0 text-success-foreground"
                      aria-hidden="true"
                    />
                    <div>
                      <p className="text-sm font-medium">
                        Permisos solicitados
                      </p>
                      <ul className="mt-2 space-y-1 text-sm text-muted-foreground">
                        <li>Consultar saldos</li>
                        <li>Consultar movimientos</li>
                      </ul>
                    </div>
                  </div>
                </div>
                <p className="text-sm text-muted-foreground">
                  Podés revocar el acceso desde Billeteras.
                </p>
                <label className="flex cursor-pointer items-start gap-3 rounded-lg py-1 text-sm leading-5">
                  <Checkbox
                    checked={modal.consent}
                    onCheckedChange={(checked) =>
                      setModal({ ...modal, consent: checked === true })
                    }
                    aria-label="Acepto los permisos solicitados"
                    className="mt-0.5"
                  />
                  <span>
                    Entiendo qué datos se compartirán y autorizo la conexión.
                  </span>
                </label>
                <DialogFooter>
                  <Button
                    variant="outline"
                    onClick={() =>
                      setModal({ ...modal, provider: null, consent: false })
                    }
                  >
                    Volver
                  </Button>
                  <Button
                    onClick={() => onPerform("link", modal.provider!)}
                    disabled={!modal.consent}
                  >
                    <ShieldCheck aria-hidden="true" />
                    Autorizar
                  </Button>
                </DialogFooter>
              </>
            ) : (
              <>
                <div className="space-y-2">
                  {providers.map((provider) => {
                    const alreadyLinked = usedProviders.has(provider.id);
                    const chosen = modal.provider === provider.id;
                    return (
                      <button
                        key={provider.id}
                        type="button"
                        disabled={alreadyLinked}
                        onClick={() =>
                          setModal({ ...modal, provider: provider.id })
                        }
                        aria-pressed={chosen}
                        className="flex w-full items-center gap-3 rounded-xl border bg-card p-3 text-left transition-colors hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-55"
                      >
                        <ProviderMark provider={provider.id} />
                        <span className="min-w-0 flex-1">
                          <span className="block text-sm font-medium">
                            {provider.name}
                          </span>
                          <span className="block text-xs text-muted-foreground">
                            {alreadyLinked
                              ? "Ya está vinculado"
                              : "Disponible para vincular"}
                          </span>
                        </span>
                        {chosen && (
                          <Check aria-hidden="true" className="size-4" />
                        )}
                      </button>
                    );
                  })}
                </div>
                {!providers.some(
                  (provider) => !usedProviders.has(provider.id),
                ) && (
                  <p className="rounded-lg bg-muted p-3 text-sm text-muted-foreground">
                    Ya vinculaste todos los proveedores disponibles. Revocá una
                    conexión si querés volver a vincularla.
                  </p>
                )}
                <DialogFooter>
                  <Button variant="outline" onClick={onDismiss}>
                    Cancelar
                  </Button>
                  <Button
                    onClick={() => setModal({ ...modal, consent: false })}
                    disabled={!modal.provider}
                  >
                    Continuar
                    <ChevronDown aria-hidden="true" className="-rotate-90" />
                  </Button>
                </DialogFooter>
              </>
            )}
          </>
        ) : modal.kind === "operation" ? (
          <>
            <DialogHeader>
              <DialogTitle>
                {modal.operation === "revoke"
                  ? "¿Revocar el acceso a esta billetera?"
                  : "Volver a autorizar Junco"}
              </DialogTitle>
              <DialogDescription>
                {modal.operation === "revoke"
                  ? `InterWallets dejará de consultar ${modal.account.providerName}. Los datos de demostración ya cargados no se eliminan.`
                  : "Junco volverá a compartir los saldos y movimientos que autorizaste."}
              </DialogDescription>
            </DialogHeader>
            {operationState === "idle" ? (
              <DialogFooter>
                <Button variant="outline" onClick={onDismiss}>
                  Cancelar
                </Button>
                <Button
                  variant={
                    modal.operation === "revoke" ? "destructive" : "default"
                  }
                  onClick={() => onPerform(modal.operation, modal.account.id)}
                >
                  {modal.operation === "revoke"
                    ? "Revocar acceso"
                    : "Autorizar de nuevo"}
                </Button>
              </DialogFooter>
            ) : (
              <OperationFeedback
                state={operationState}
                message={operationMessage}
                onRetry={() => onPerform(modal.operation, modal.account.id)}
                onDone={onDismiss}
              />
            )}
          </>
        ) : null}
      </DialogContent>
    </Dialog>
  );
}

function OperationFeedback({
  state,
  message,
  onRetry,
  onDone,
}: {
  state: OperationState;
  message: string;
  onRetry: () => void;
  onDone: () => void;
}) {
  return (
    <div className="space-y-4" aria-live="polite">
      <div className="flex items-start gap-3 rounded-xl bg-muted p-4">
        {state === "pending" ? (
          <Spinner aria-hidden="true" className="mt-0.5" />
        ) : state === "success" ? (
          <CircleCheck
            aria-hidden="true"
            className="mt-0.5 size-5 text-success-foreground"
          />
        ) : (
          <AlertCircle
            aria-hidden="true"
            className="mt-0.5 size-5 text-destructive"
          />
        )}
        <p className="text-sm">{message}</p>
      </div>
      {state === "success" && (
        <Button onClick={onDone} className="w-full">
          Listo
        </Button>
      )}
      {state === "error" && (
        <div className="flex justify-end gap-2">
          <Button variant="outline" onClick={onDone}>
            Cerrar
          </Button>
          <Button onClick={onRetry}>Reintentar</Button>
        </div>
      )}
    </div>
  );
}
