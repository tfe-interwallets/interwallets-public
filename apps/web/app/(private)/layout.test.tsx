import { renderToStaticMarkup } from "react-dom/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { demoNotificationCookie } from "@/lib/access/session";
import PrivateLayout from "./layout";

const mocks = vi.hoisted(() => ({
  auth: vi.fn(),
  cookies: vi.fn(),
  redirect: vi.fn(),
  header: vi.fn<(props: Record<string, unknown>) => null>(() => null),
}));

vi.mock("next/navigation", () => ({ redirect: mocks.redirect }));
vi.mock("next/headers", () => ({ cookies: mocks.cookies }));
vi.mock("@/lib/access/auth", () => ({ auth: mocks.auth }));
vi.mock("./_components/private-header", () => ({
  PrivateHeader: mocks.header,
}));

const healthySession = {
  user: { name: "Ana", email: "ana@example.test" },
};

// React calls the header as a plain function component; its props are the first argument.
const headerProps = () => mocks.header.mock.lastCall?.[0];

const renderLayout = async () =>
  renderToStaticMarkup(await PrivateLayout({ children: null }));

beforeEach(() => {
  // Next's redirect() throws to stop rendering; the mock does the same.
  mocks.redirect.mockReset().mockImplementation(() => {
    throw new Error("NEXT_REDIRECT");
  });
  mocks.header.mockClear();
  mocks.cookies.mockResolvedValue({ get: () => undefined });
});

describe("PrivateLayout", () => {
  it("sends a visitor without session to the login", async () => {
    mocks.auth.mockResolvedValue(null);

    await expect(PrivateLayout({ children: null })).rejects.toThrow(
      "NEXT_REDIRECT",
    );
    expect(mocks.redirect).toHaveBeenCalledWith("/login");
    expect(mocks.header).not.toHaveBeenCalled();
  });

  it("sends the user to the login when the Keycloak refresh failed", async () => {
    mocks.auth.mockResolvedValue({
      ...healthySession,
      error: "RefreshAccessTokenError",
    });

    await expect(PrivateLayout({ children: null })).rejects.toThrow(
      "NEXT_REDIRECT",
    );
    expect(mocks.redirect).toHaveBeenCalledWith("/login");
    expect(mocks.header).not.toHaveBeenCalled();
  });

  it("renders the shell for a healthy session", async () => {
    mocks.auth.mockResolvedValue(healthySession);

    const html = await renderLayout();

    expect(mocks.redirect).not.toHaveBeenCalled();
    expect(html).toContain('id="private-shell"');
    expect(headerProps()).toMatchObject({
      notificationRead: false,
      userName: "Ana",
      userEmail: "ana@example.test",
    });
  });

  it("reports the notifications as read when their cookie says so", async () => {
    mocks.auth.mockResolvedValue(healthySession);
    mocks.cookies.mockResolvedValue({
      get: (name: string) =>
        name === demoNotificationCookie ? { value: "read" } : undefined,
    });

    await renderLayout();

    expect(headerProps()).toMatchObject({ notificationRead: true });
  });

  it("falls back to the email and then to generic labels for the header", async () => {
    mocks.auth.mockResolvedValueOnce({
      user: { email: "ana@example.test" },
    });
    await renderLayout();
    expect(headerProps()).toMatchObject({
      userName: "ana@example.test",
      userEmail: "ana@example.test",
    });

    mocks.auth.mockResolvedValueOnce({ user: {} });
    await renderLayout();
    expect(headerProps()).toMatchObject({
      userName: "Usuario",
      userEmail: "Sesión de Keycloak",
    });
  });
});
