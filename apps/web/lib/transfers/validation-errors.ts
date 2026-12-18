// Shared by the BFF allowlist and the integrated transfer screen.
const messages = {
  insufficient_funds: "Saldo insuficiente en la cuenta de origen.",
  balance_unavailable:
    "No pudimos verificar el saldo de origen. Probá de nuevo más tarde.",
  currency_mismatch: "Elegí dos cuentas de la misma moneda.",
  same_account: "Elegí dos cuentas distintas.",
  unsupported_provider: "Una de las billeteras no admite transferencias.",
  account_unavailable:
    "Una de las cuentas no está disponible para transferir. Revisá los permisos en Billeteras.",
};

export function isTransferValidationCode(
  code: unknown,
): code is keyof typeof messages {
  return typeof code === "string" && Object.hasOwn(messages, code);
}

export function validationMessage(code: keyof typeof messages) {
  return messages[code];
}
