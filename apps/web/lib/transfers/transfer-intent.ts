import { bffFetch } from "@/lib/bff";
import type {
  Account,
  Pending,
  TransferDraft,
  TransferIntent,
  TransferResult,
} from "./types";

export function readPending(
  value: string | null,
  owner: string,
): Pending | null {
  try {
    const parsed = JSON.parse(value ?? "null");
    const intent = parsed?.intent;
    return parsed?.owner === owner &&
      typeof parsed.key === "string" &&
      intent?.intentId &&
      typeof intent.currency === "string" &&
      Number.isSafeInteger(intent.cents) &&
      intent.cents > 0 &&
      typeof intent.account === "string" &&
      typeof intent.destination === "string" &&
      Number.isFinite(Date.parse(intent.expiresAt))
      ? parsed
      : null;
  } catch {
    return null;
  }
}

export function eligible(accounts: Account[], source: string) {
  const currency = accounts.find((a) => a.id === source)?.currency;
  return accounts.filter((a) => a.id !== source && a.currency === currency);
}

export function centsFromInput(value: string) {
  if (!/^\d+(?:[.,]\d{1,2})?$/.test(value)) return null;
  const [whole, fraction = ""] = value.split(/[.,]/);
  const cents = Number(whole + fraction.padEnd(2, "0"));
  return Number.isSafeInteger(cents) && cents > 0 ? cents : null;
}

export function reviewTransfer(
  draft: TransferDraft,
  key: string,
  orderId?: string,
) {
  return bffFetch<TransferIntent>("transfers/intents", {
    method: "POST",
    body: { ...draft, orderId },
    headers: { "Idempotency-Key": key },
  });
}

export function confirmTransfer(intent: TransferIntent, key: string) {
  const { account, destination, cents, orderId, intentId } = intent;
  return bffFetch<TransferResult>("transfers", {
    method: "POST",
    body: { account, destination, cents, orderId, intentId },
    headers: { "Idempotency-Key": key },
  });
}
