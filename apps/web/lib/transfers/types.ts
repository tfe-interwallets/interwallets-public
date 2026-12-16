export type Account = {
  id: string;
  providerCode: string;
  maskedRef: string;
  currency: string;
};
export type TransferDraft = {
  account: string;
  destination: string;
  cents: number;
};
export type TransferIntent = TransferDraft & {
  intentId: string;
  expiresAt: string;
  currency: string;
  orderId?: string;
};
export type Transfer = TransferDraft & {
  id: string;
  occurredAt: string;
  currency: string;
  status: "pending" | "completed" | "rejected";
  rejection?: string;
  nextAction?: "RENEW" | "RECONFIRM";
};
export type TransferResult = {
  transfer: Transfer;
  snapshot: { history: Transfer[] };
};
export type Pending = {
  owner: string;
  key: string;
  intent: TransferIntent;
  attempted?: boolean;
};
