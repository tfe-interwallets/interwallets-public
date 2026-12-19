// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { ConsentProvider, WalletView } from "@/lib/wallets/types";
import { AccountAvatar } from "../../_components/account-avatar";
import { WalletDialog } from "./wallet-dialog";
import { WalletAvatar, WalletCard, WalletCardSkeleton } from "./wallet-card";

/* Server-side render of the Billeteras card: checks the text of each link status. */

const text = (html: string) =>
  html
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim();

const linked: ConsentProvider = {
  id: "sim-a",
  name: "Simulador A",
  status: "linked",
  supportsTransfers: true,
  scope: "READ",
  expiresAt: null,
  accounts: [{ id: "acc-1", currency: "ARS", maskedRef: "****0001" }],
};

const view: WalletView = {
  providers: [linked],
  unavailable: [],
  balances: {
    consultedAt: "2026-12-01T19:00:00-03:00",
    totals: [],
    providers: [
      {
        providerId: "sim-a",
        name: "Simulador A",
        status: "ok",
        accounts: [
          {
            accountId: "acc-1",
            maskedRef: "****0001",
            currency: "ARS",
            balanceType: "AVAILABLE",
            cents: 99_900,
            updatedAt: "2026-12-01T18:00:00-03:00",
            stale: true,
          },
        ],
      },
    ],
  },
};

const noop = () => undefined;

function card(
  provider: ConsentProvider,
  props: Partial<Parameters<typeof WalletCard>[0]> = {},
) {
  return renderToStaticMarkup(
    <WalletCard
      provider={provider}
      view={view}
      unavailable={false}
      syncing={false}
      compact={false}
      onOptions={noop}
      onRevoke={noop}
      onRelink={noop}
      onRetry={noop}
      {...props}
    />,
  );
}

describe("WalletCard", () => {
  it.each([true, false])(
    "respects supportsTransfers=%s when linking and upgrading",
    (supportsTransfers) => {
      const provider = { ...linked, supportsTransfers };
      const dialog = renderToStaticMarkup(
        <WalletDialog
          preview
          compact={false}
          panel={{ kind: "link", provider }}
          open
          busy={false}
          snapshot={view}
          onClose={noop}
          onChange={noop}
          onConfirm={noop}
          finalFocus={() => null}
        />,
      );
      expect(dialog.includes("Permitir transferencias")).toBe(
        supportsTransfers,
      );
      expect(card(provider).includes("Ampliar permiso")).toBe(
        supportsTransfers,
      );
    },
  );

  it("shows a linked provider with its accounts, balance and options", () => {
    const html = card(linked);

    expect(text(html)).toContain("Simulador A Permiso activo Vinculado");
    expect(text(html)).toContain("Cuenta en ARS Cuenta ···· 0001");
    expect(text(html)).toContain("Disponible en ARS · Dato antiguo");
    expect(text(html)).toContain("$ 999,00");
    expect(html).toContain('aria-label="Opciones de Simulador A"');
    expect(html).toContain('href="/movements?provider=sim-a&amp;account=0001"');
  });

  it("shows the consent expiry when there is one", () => {
    expect(
      text(card({ ...linked, expiresAt: "2026-12-31T23:59:00-03:00" })),
    ).toContain("Permiso hasta");
  });

  it("uses a menu button instead of the popover in the compact layout", () => {
    const html = card(linked, { compact: true });

    expect(html).toContain('aria-haspopup="dialog"');
  });

  it("shows a retry button and an unknown amount when the provider does not answer", () => {
    const html = text(card(linked, { unavailable: true }));

    expect(html).toContain("Sin respuesta");
    expect(html).toContain("Reintentar");
    expect(html).toContain("Disponible en ARS Desconocido");
    expect(html).not.toContain("Dato antiguo");
    expect(html).not.toContain("Vinculado");
  });

  it("says it is querying while it syncs", () => {
    expect(text(card(linked, { unavailable: true, syncing: true }))).toContain(
      "Consultando…",
    );
  });

  it("shows an unknown amount when query-service did not answer", () => {
    expect(text(card(linked, { view: { ...view, balances: null } }))).toContain(
      "Saldo en ARS Desconocido",
    );
  });

  it("offers to link again a revoked provider, without options", () => {
    const html = card({ ...linked, status: "revoked", accounts: [] });

    expect(text(html)).toContain("Permiso retirado Revocado");
    expect(text(html)).toContain(
      "Interwallets ya no puede consultar tus cuentas de Simulador A.",
    );
    expect(text(html)).toContain("Vincular de nuevo");
    expect(html).not.toContain("Opciones de");
  });

  it("offers to renew an expired consent", () => {
    const html = text(
      card({ ...linked, status: "expired" }, { unavailable: true }),
    );

    expect(html).toContain("Permiso vencido Vencido");
    expect(html).toContain("hasta que lo renueves");
    expect(html).toContain("Renovar permiso");
    expect(html).not.toContain("Reintentar");
  });

  it("renders the loading skeleton", () => {
    expect(renderToStaticMarkup(<WalletCardSkeleton />)).toContain(
      'aria-hidden="true"',
    );
  });
});

describe("avatars", () => {
  it("shows the provider initial with its colour", () => {
    const html = renderToStaticMarkup(
      <WalletAvatar provider={{ id: "sim-b", name: "simulador B" }} />,
    );

    expect(html).toContain("bg-accent");
    expect(text(html)).toBe("S");
  });

  it("shows up to two initials of the account name, or IW", () => {
    expect(
      text(renderToStaticMarkup(<AccountAvatar name="ana maría lópez" />)),
    ).toBe("AM");
    expect(text(renderToStaticMarkup(<AccountAvatar name="  " />))).toBe("IW");
    expect(text(renderToStaticMarkup(<AccountAvatar />))).toBe("I");
  });
});
