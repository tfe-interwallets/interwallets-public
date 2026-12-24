import { renderToStaticMarkup } from "react-dom/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import RootLayout, { metadata } from "./layout";

const mocks = vi.hoisted(() => ({ connection: vi.fn() }));

vi.mock("next/server", () => ({ connection: mocks.connection }));
vi.mock("./globals.css", () => ({}));

beforeEach(() => {
  mocks.connection.mockReset().mockResolvedValue(undefined);
});

describe("RootLayout", () => {
  it("renders every page on request, so the CSP nonce from proxy.ts reaches its scripts", async () => {
    await RootLayout({ children: null });
    expect(mocks.connection).toHaveBeenCalledOnce();
  });

  it("renders the page inside a Spanish document", async () => {
    const html = renderToStaticMarkup(
      await RootLayout({ children: <p>contenido</p> }),
    );
    expect(html).toContain('<html lang="es">');
    expect(html).toContain('<body class="relative"><p>contenido</p></body>');
  });

  it("names the app in the metadata", () => {
    expect(metadata.title).toBe("Interwallets");
  });
});
