import { BffError } from "@/lib/bff";
import type { Transfer } from "./types";
import {
  isTransferValidationCode,
  validationMessage,
} from "./validation-errors";

const duplicateWarning = "No vuelvas a enviar esta transferencia.";

const failureMessages = {
  review: "No pudimos revisar los datos. No se envió ninguna transferencia.",
  resume: "No pudimos reanudar la orden. Consultá su estado en el historial.",
  check:
    "No pudimos consultar el estado. Volvé a consultarlo desde el historial.",
  confirm: `No recibimos confirmación. ${duplicateWarning} Consultá el historial o usá la misma revisión para recuperar el resultado.`,
};

export type TransferAction = keyof typeof failureMessages;

export function transferFailure(action: TransferAction, error: unknown) {
  if (action === "check") return failureMessages.check;
  if (error instanceof BffError) {
    if (error.status === 409)
      return "La intención venció o los datos cambiaron. Revisá el historial antes de volver a empezar.";
    if (error.status === 400) {
      if (isTransferValidationCode(error.code))
        return validationMessage(error.code);
      return "Revisá las cuentas, sus permisos, la moneda y el saldo disponible.";
    }
  }
  return failureMessages[action];
}

export const transferStates = {
  pending: "Pendiente de verificación",
  completed: "Completada",
  rejected: "Rechazada",
};

export function transferGuidance(transfer: Transfer): string {
  if (transfer.status === "pending") {
    if (transfer.nextAction === "RENEW")
      return (
        duplicateWarning + " Renová el permiso para continuar con esta orden."
      );
    if (transfer.nextAction === "RECONFIRM")
      return duplicateWarning + " Revisá la misma orden para reanudarla.";
    return (
      duplicateWarning +
      " Estamos verificando el resultado. Podés consultar el estado en el historial."
    );
  }
  if (transfer.status === "rejected") {
    return transfer.rejection === "balance"
      ? validationMessage("insufficient_funds")
      : "El proveedor rechazó la operación.";
  }
  return "";
}
