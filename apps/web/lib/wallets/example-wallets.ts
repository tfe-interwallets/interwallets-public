import type { ConsentProvider, WalletView } from "./types";

/**
 * Static example for the quick guide: two providers of the catalog, none linked yet (empty state with
 * «Vincular»). Names as consent-service returns them.
 */
const providers: ConsentProvider[] = [
  {
    id: "sim-a",
    name: "Simulador A",
    status: "not_linked",
    scope: null,
    expiresAt: null,
    accounts: [],
  },
  {
    id: "sim-b",
    name: "Simulador B",
    status: "not_linked",
    scope: null,
    expiresAt: null,
    accounts: [],
  },
];

export const exampleWalletView: WalletView = {
  providers,
  unavailable: [],
  balances: null,
};

/** Provider shown in the consent dialog of the guide. */
export const exampleLinkProvider = providers[1];
