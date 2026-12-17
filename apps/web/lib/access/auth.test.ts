// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

type JwtCallback = (args: {
  token: Record<string, unknown>;
  account?: Record<string, unknown> | null;
}) => Promise<Record<string, unknown>>;
type SessionCallback = (args: {
  session: { user?: { id?: string } };
  token: Record<string, unknown>;
}) => Promise<{ user?: { id?: string } }>;

const nextAuthConfig = vi.hoisted(() => ({
  current: undefined as
    { callbacks: { jwt: JwtCallback; session: SessionCallback } } | undefined,
}));

vi.mock("next-auth", () => ({
  default: (config: typeof nextAuthConfig.current) => {
    nextAuthConfig.current = config;
    return { handlers: {}, auth: vi.fn(), signIn: vi.fn(), signOut: vi.fn() };
  },
}));
vi.mock("next-auth/providers/keycloak", () => ({ default: {} }));

await import("./auth");
const { jwt, session } = nextAuthConfig.current!.callbacks;

const NOW = 1_800_000_000;
const fetchMock = vi.fn();

beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(NOW * 1000);
  vi.stubGlobal("fetch", fetchMock);
  vi.stubEnv("AUTH_KEYCLOAK_ISSUER", "https://idp.example/realms/iw/");
  vi.stubEnv("AUTH_KEYCLOAK_ID", "web");
  vi.stubEnv("AUTH_KEYCLOAK_SECRET", "secret");
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
  fetchMock.mockReset();
});

describe("jwt callback", () => {
  it("stores the Keycloak tokens on sign-in", async () => {
    const token = await jwt({
      token: { sub: "user-1", error: "RefreshAccessTokenError" },
      account: {
        provider: "keycloak",
        access_token: "access",
        refresh_token: "refresh",
        expires_at: NOW + 300,
        id_token: "id",
      },
    });

    expect(token).toMatchObject({
      accessToken: "access",
      refreshToken: "refresh",
      accessTokenExpiresAt: NOW + 300,
      idToken: "id",
      error: undefined,
    });
  });

  it("keeps a token that is not close to expiring", async () => {
    const current = { accessToken: "a", accessTokenExpiresAt: NOW + 120 };

    expect(await jwt({ token: current })).toBe(current);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("returns the token unchanged when it cannot be refreshed", async () => {
    const current = { accessToken: "a", accessTokenExpiresAt: NOW + 10 };

    expect(await jwt({ token: current })).toBe(current);
  });

  it("refreshes a token that expires within the refresh window", async () => {
    fetchMock.mockResolvedValue(
      Response.json({
        access_token: "new-access",
        refresh_token: "new-refresh",
        expires_in: 300,
        id_token: "new-id",
      }),
    );

    const token = await jwt({
      token: {
        accessToken: "old",
        refreshToken: "refresh",
        accessTokenExpiresAt: NOW + 30,
        idToken: "id",
      },
    });

    expect(token).toMatchObject({
      accessToken: "new-access",
      refreshToken: "new-refresh",
      accessTokenExpiresAt: NOW + 300,
      idToken: "new-id",
      error: undefined,
    });
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe(
      "https://idp.example/realms/iw/protocol/openid-connect/token",
    );
    const body = init.body as URLSearchParams;
    expect(body.get("grant_type")).toBe("refresh_token");
    expect(body.get("refresh_token")).toBe("refresh");
    expect(body.get("client_id")).toBe("web");
  });

  it("keeps the previous refresh and id tokens when Keycloak does not rotate them", async () => {
    fetchMock.mockResolvedValue(
      Response.json({ access_token: "new-access", expires_in: 60 }),
    );

    const token = await jwt({
      token: {
        refreshToken: "refresh",
        idToken: "id",
        accessTokenExpiresAt: 1,
      },
    });

    expect(token).toMatchObject({ refreshToken: "refresh", idToken: "id" });
  });

  it.each([
    ["Keycloak rejects the refresh", () => new Response("", { status: 400 })],
    [
      "Keycloak answers without a token",
      () => Response.json({ expires_in: 60 }),
    ],
  ])("marks the token as failed when %s", async (_case, answer) => {
    fetchMock.mockResolvedValue(answer());

    const token = await jwt({
      token: { accessToken: "old", refreshToken: "refresh" },
    });

    expect(token).toMatchObject({
      accessToken: undefined,
      error: "RefreshAccessTokenError",
    });
  });

  it("marks the token as failed without calling Keycloak when it is not configured", async () => {
    vi.stubEnv("AUTH_KEYCLOAK_SECRET", "");

    const token = await jwt({ token: { refreshToken: "refresh" } });

    expect(token.error).toBe("RefreshAccessTokenError");
    expect(fetchMock).not.toHaveBeenCalled();
  });
});

describe("session callback", () => {
  it("exposes the user id and keeps the server auth data out of the JSON session", async () => {
    const result = await session({
      session: { user: {} },
      token: { sub: "user-1", accessToken: "secret", accessTokenExpiresAt: 5 },
    });

    expect(result.user?.id).toBe("user-1");
    expect(JSON.stringify(result)).not.toContain("secret");
    expect(
      (result as unknown as { __serverAuth: { accessToken: string } })
        .__serverAuth.accessToken,
    ).toBe("secret");
  });

  it("uses an empty id when the token has no subject and tolerates a session without user", async () => {
    expect((await session({ session: { user: {} }, token: {} })).user?.id).toBe(
      "",
    );
    expect((await session({ session: {}, token: {} })).user).toBeUndefined();
  });

  it("exposes a failed Keycloak refresh so the browser and the private layout can log out", async () => {
    const result = await session({
      session: { user: {} },
      token: { sub: "user-1", error: "RefreshAccessTokenError" },
    });

    expect((result as unknown as { error?: string }).error).toBe(
      "RefreshAccessTokenError",
    );
    expect(JSON.stringify(result)).toContain("RefreshAccessTokenError");
    expect(
      (result as unknown as { __serverAuth: { error?: string } }).__serverAuth
        .error,
    ).toBe("RefreshAccessTokenError");
  });

  it("does not add an error to a healthy session", async () => {
    const result = await session({
      session: { user: {} },
      token: { sub: "user-1" },
    });

    expect(result).not.toHaveProperty("error");
  });
});
