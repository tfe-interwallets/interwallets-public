import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import NotFound, { metadata } from "./not-found";

describe("NotFound", () => {
  it("explains the missing page and links back to the start", () => {
    const html = renderToStaticMarkup(<NotFound />);
    expect(html).toContain("Página no encontrada");
    expect(html).toContain("La dirección no existe o ya no está disponible.");
    expect(html).toMatch(/<a[^>]*href="\/login"[^>]*>Ir al inicio<\/a>/);
  });

  it("does not render inline styles, which the CSP would block", () => {
    const html = renderToStaticMarkup(<NotFound />);
    expect(html).not.toContain("<style");
    expect(html).not.toContain("style=");
  });

  it("titles the tab", () => {
    expect(metadata.title).toBe("Página no encontrada · Interwallets");
  });
});
