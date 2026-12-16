import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it, vi } from "vitest";

/* Server-side render of the login form: academic-prototype notice and Keycloak sign-in. */

vi.mock("@/lib/access/sign-in", () => ({
  signInWithKeycloak: vi.fn(),
}));

const { AccessForm } = await import("./access-form");

const text = (html: string) =>
  html
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim();

describe("AccessForm", () => {
  const html = renderToStaticMarkup(<AccessForm />);

  it("warns that it is an academic prototype with fictitious data", () => {
    expect(html).toContain('role="note"');
    expect(text(html)).toContain("Prototipo académico");
    expect(text(html)).toContain(
      "Datos ficticios. No ingreses credenciales reales.",
    );
  });

  it("labels the form with its heading", () => {
    expect(html).toMatch(/<form[^>]*aria-labelledby="access-title"/);
    expect(html).toMatch(/<h1[^>]*id="access-title"[^>]*>Iniciá sesión<\/h1>/);
    expect(text(html)).toContain("Continuá de forma segura con InterWallets.");
  });

  it("submits the sign-in through Keycloak", () => {
    expect(html).toMatch(/<button[^>]*type="submit"/);
    expect(text(html)).toContain("Ingresar con Keycloak");
  });

  it("hides the decorative icons from assistive technology", () => {
    expect(html.match(/<svg[^>]*aria-hidden="true"/g)).toHaveLength(2);
  });
});
