import { renderToStaticMarkup } from "react-dom/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ProfilePage from "./page";

const mocks = vi.hoisted(() => ({ auth: vi.fn() }));

vi.mock("@/lib/access/auth", () => ({ auth: mocks.auth }));

const renderPage = async () => renderToStaticMarkup(await ProfilePage());

beforeEach(() => {
  mocks.auth.mockReset();
});

describe("ProfilePage", () => {
  it("shows the name, email and initials of the Keycloak session", async () => {
    mocks.auth.mockResolvedValue({
      user: { name: "Ana Pérez", email: "ana@example.test" },
    });

    const html = await renderPage();

    expect(html).toContain("Mi perfil");
    expect(html).toContain("Ana Pérez");
    expect(html).toContain("ana@example.test");
    expect(html).toContain(">AP<");
  });

  it("uses the email as the name when the session has no name", async () => {
    mocks.auth.mockResolvedValue({ user: { email: "ana@example.test" } });

    const html = await renderPage();

    expect(html).toMatch(/<h2[^>]*>ana@example\.test<\/h2>/);
    expect(html).toMatch(/<p[^>]*>ana@example\.test<\/p>/);
  });

  it("falls back to generic labels without session data", async () => {
    mocks.auth.mockResolvedValue(null);

    const html = await renderPage();

    expect(html).toMatch(/<h2[^>]*>Usuario<\/h2>/);
    expect(html).toContain("Cuenta de InterWallets");
  });
});
