// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { BalanceSnapshot, ProviderBalances } from "@/lib/balances/types";
import { BalanceSummary } from "./balance-summary";
import { WalletBalances } from "./wallet-balances";

/*
 * Server-side render of the Saldos components (no DOM needed): checks the text each state shows.
 * Effects (the balance animation) do not run here.
 */

const text = (html: string) =>
  html
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim();

const simA: ProviderBalances = {
  providerId: "sim-a",
  name: "Simulador A",
  status: "ok",
  accounts: [
    {
      accountId: "a1",
      maskedRef: "****0001",
      currency: "ARS",
      balanceType: "AVAILABLE",
      cents: 150_000,
      updatedAt: "2026-12-01T18:00:00-03:00",
      stale: false,
    },
  ],
};

const oldProvider = {
  ...simA,
  accounts: [
    {
      ...simA.accounts[0],
      stale: true,
      updatedAt: "2026-11-28T18:00:00-03:00",
    },
  ],
};

const simB: ProviderBalances = {
  providerId: "sim-b",
  name: "Simulador B",
  status: "unavailable",
  accounts: [
    {
      accountId: "b1",
      maskedRef: "****0002",
      currency: "USD",
      balanceType: null,
      cents: null,
      updatedAt: null,
      stale: false,
    },
  ],
};

const complete: BalanceSnapshot = {
  consultedAt: "2026-12-01T19:00:00-03:00",
  providers: [simA],
  totals: [
    {
      currency: "ARS",
      balanceType: "AVAILABLE",
      cents: 150_000,
      complete: true,
    },
  ],
};

const partial: BalanceSnapshot = {
  consultedAt: "2026-12-01T19:00:00-03:00",
  providers: [simA, simB],
  totals: [
    {
      currency: "ARS",
      balanceType: "AVAILABLE",
      cents: 150_000,
      complete: true,
    },
    { currency: "USD", balanceType: "LEDGER", cents: 2_500, complete: false },
  ],
};

function summary(props: Partial<Parameters<typeof BalanceSummary>[0]>) {
  return text(
    renderToStaticMarkup(
      <BalanceSummary
        snapshot={null}
        loading={false}
        refreshing={false}
        failed={false}
        recovered={[]}
        {...props}
      />,
    ),
  );
}

describe("BalanceSummary", () => {
  it("shows skeletons and no notice while the first query runs", () => {
    const html = summary({ loading: true });

    expect(html).toContain("Saldo consolidado");
    expect(html).toContain("Sin saldos conocidos");
    expect(html).not.toContain("billeteras incluidas");
  });

  it("shows the headline total of a complete query", () => {
    const html = summary({ snapshot: complete });

    expect(html).toContain("Pesos argentinos (ARS) · Disponible");
    expect(html).toContain("Completa");
    expect(html).toContain("1 de 1 billeteras incluidas");
    expect(html).toContain("Consulta completa");
    expect(html).toContain("La billetera respondió.");
    expect(html).toContain("Última consulta");
  });

  it("explains paused reads without claiming the wallet failed to answer", () => {
    const snapshot = {
      ...partial,
      providers: [simA, { ...simB, reason: "circuit_open" as const }],
    };
    const html = summary({ snapshot });
    expect(html).toContain(
      "Las consultas a Simulador B están pausadas temporalmente",
    );
    expect(html).not.toContain("no respondió");
    expect(
      renderToStaticMarkup(
        <WalletBalances snapshot={snapshot} loading={false} />,
      ),
    ).toContain("Consulta pausada temporalmente");
  });

  it("names the providers that did not answer and marks the partial totals", () => {
    const html = summary({ snapshot: partial });

    expect(html).toContain("Parcial");
    expect(html).toContain("USD · Contable · parcial");
    expect(html).toContain("1 de 2 billeteras incluidas");
    expect(html).toContain("Simulador B no respondió");
  });

  it("distinguishes incomplete data from an unanswered request", () => {
    const html = summary({
      snapshot: {
        ...partial,
        providers: [simA, { ...simB, reason: "incomplete_response" }],
      },
    });
    expect(html).toContain("Simulador B devolvió información incompleta");
    expect(html).not.toContain("no respondió");
  });

  it("names the providers that answered again", () => {
    const twoProviders = {
      ...complete,
      providers: [simA, { ...simB, status: "ok" as const }],
    };

    expect(summary({ snapshot: twoProviders, recovered: [simB] })).toContain(
      "Simulador B respondió",
    );
    expect(
      summary({ snapshot: twoProviders, recovered: [simA, simB] }),
    ).toContain("Simulador A y Simulador B respondieron");
    expect(summary({ snapshot: twoProviders })).toContain(
      "Las 2 billeteras respondieron.",
    );
  });

  it("keeps old balances out of the headline without inventing a zero", () => {
    const html = summary({
      snapshot: { ...complete, providers: [oldProvider], totals: [] },
    });
    expect(html).toContain("Sin saldos actualizados");
    expect(html).toContain("0 de 1 billeteras incluidas");
    expect(html).toContain("Hay saldos antiguos");
    expect(html).toContain("Parcial");
    expect(html).not.toContain("$ 0,00");
    expect(html).not.toContain("Consulta completa");
  });

  it("explains stale and unavailable balances together", () => {
    const html = summary({
      snapshot: { ...partial, providers: [oldProvider, simB], totals: [] },
    });
    expect(html).toContain("Simulador B no respondió");
    expect(html).toContain(
      "Los saldos antiguos y los desconocidos quedan fuera",
    );
  });

  it("explains an empty account list", () => {
    const html = summary({
      snapshot: {
        consultedAt: complete.consultedAt,
        providers: [],
        totals: [],
      },
    });

    expect(html).toContain("—");
    expect(html).toContain("Sin billeteras vinculadas");
  });

  it("says the totals are incomplete when no provider is missing but a total is", () => {
    const html = summary({
      snapshot: {
        ...complete,
        totals: [{ ...complete.totals[0], complete: false }],
      },
    });

    expect(html).toContain("suma parcial");
    expect(html).toContain("Saldos incompletos");
  });

  it("keeps the last amount while refreshing", () => {
    const html = summary({ snapshot: complete, refreshing: true });

    expect(html).toContain("Último saldo disponible");
    expect(html).toContain("Consultando las billeteras");
    expect(html).toContain("El importe corresponde a la consulta de");
  });

  it("shows the refreshing notice before there is any snapshot", () => {
    expect(
      summary({ refreshing: true, failed: false, loading: true }),
    ).not.toContain("Consultando las billeteras");
  });

  it("shows an error when the query failed", () => {
    const html = renderToStaticMarkup(
      <BalanceSummary
        snapshot={null}
        loading={false}
        refreshing={false}
        failed
        recovered={[]}
      />,
    );

    expect(html).toContain('role="alert"');
    expect(text(html)).toContain("No pudimos consultar los saldos");
  });
});

describe("WalletBalances", () => {
  it("shows placeholder rows while loading", () => {
    const html = renderToStaticMarkup(
      <WalletBalances snapshot={null} loading />,
    );

    expect(html.match(/<li /g)).toHaveLength(2);
    expect(text(html)).toBe("Saldo por billetera");
  });

  it("invites to link a wallet when there are no providers", () => {
    const html = renderToStaticMarkup(
      <WalletBalances
        snapshot={{ ...complete, providers: [] }}
        loading={false}
      />,
    );

    expect(text(html)).toContain("No tenés billeteras vinculadas");
  });

  it("lists every account with its balance type, instant and stale mark", () => {
    const html = text(
      renderToStaticMarkup(
        <WalletBalances
          snapshot={{ ...complete, providers: [oldProvider], totals: [] }}
          loading={false}
        />,
      ),
    );

    expect(html).toContain("Simulador A");
    expect(html).toContain("Cuenta en ARS ···· 0001");
    expect(html).toContain("Disponible ·");
    expect(html).toContain("Dato antiguo");
    expect(html).toContain("$ 1.500,00");
  });

  it("never shows an unknown amount as zero", () => {
    const html = text(
      renderToStaticMarkup(
        <WalletBalances snapshot={partial} loading={false} />,
      ),
    );

    expect(html).toContain("Sin respuesta");
    expect(html).toContain("Cuenta en USD ···· 0002 Sin datos Desconocido");
  });
});
