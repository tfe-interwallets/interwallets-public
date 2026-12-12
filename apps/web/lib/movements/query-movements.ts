import {
  catalogFromAccounts,
  type AccountCatalog,
  type AccountRef,
} from "../providers/account-catalog";
import type { MovementHistory, MovementStatus } from "./demo-movements";

/** Movement as query-service returns it (contract v2). `cents` is negative for debits. */
export type QueryMovement = {
  id: string;
  accountId: string;
  title: string;
  kind: "credit" | "debit";
  status: MovementStatus;
  occurredAt: string;
  cents: number;
  currency: string;
};

/** GET /api/queries/movements (contract v2). */
export type QueryMovementHistory = {
  consultedAt: string;
  accounts: AccountRef[];
  movements: QueryMovement[];
  unavailableProviders: string[];
};

export type MovementView = {
  history: MovementHistory;
  catalog: AccountCatalog;
};

/** Adapts the contract v2 to what the movement components render: history plus the catalog that names accounts. */
export function toMovementView(response: QueryMovementHistory): MovementView {
  return {
    catalog: catalogFromAccounts(response.accounts),
    history: {
      consultedAt: response.consultedAt,
      movements: response.movements.map((movement) => ({
        id: movement.id,
        title: movement.title,
        kind: movement.kind,
        account: movement.accountId,
        occurredAt: movement.occurredAt,
        status: movement.status,
        cents: movement.cents,
        currency: movement.currency,
      })),
      unavailableWallets: response.unavailableProviders,
    },
  };
}
