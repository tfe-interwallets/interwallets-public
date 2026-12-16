// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, describe, expect, it, vi } from "vitest";

const getToken = vi.hoisted(() => vi.fn());
vi.mock("next-auth/jwt", () => ({ getToken }));

import {
  AuthenticationRequiredError,
  getServerAccessToken,
} from "./auth-token";

const future = () => Math.floor(Date.now() / 1000) + 300;

afterEach(() => {
  vi.unstubAllEnvs();
  getToken.mockReset();
});

describe("getServerAccessToken", () => {
  it("returns the access token of an active session", async () => {
    getToken.mockResolvedValue({
      sub: "user-1",
      accessToken: "access",
      accessTokenExpiresAt: future(),
    });

    await expect(
      getServerAccessToken(new Request("http://localhost:3000/api/bff/x")),
    ).resolves.toBe("access");
    expect(getToken.mock.calls[0][0].secureCookie).toBe(false);
  });

  it("reads the secure cookie when the app runs over https", async () => {
    vi.stubEnv("AUTH_URL", "https://app.example");
    getToken.mockResolvedValue({
      sub: "user-1",
      accessToken: "access",
      accessTokenExpiresAt: future(),
    });

    await getServerAccessToken(new Request("http://internal/api/bff/x"));

    expect(getToken.mock.calls[0][0].secureCookie).toBe(true);
  });

  it.each([
    ["there is no session cookie", null],
    ["the token has no access token", { sub: "u", accessTokenExpiresAt: 9e9 }],
    [
      "the access token expired",
      { sub: "u", accessToken: "a", accessTokenExpiresAt: 1 },
    ],
    [
      "the expiry is not a number",
      { sub: "u", accessToken: "a", accessTokenExpiresAt: "x" },
    ],
    [
      "the refresh failed",
      {
        sub: "u",
        accessToken: "a",
        accessTokenExpiresAt: 9e9,
        error: "RefreshAccessTokenError",
      },
    ],
  ])("requires authentication when %s", async (_case, token) => {
    getToken.mockResolvedValue(token);

    const error = await getServerAccessToken(
      new Request("http://localhost/api/bff/x"),
    ).catch((caught: unknown) => caught);

    expect(error).toBeInstanceOf(AuthenticationRequiredError);
    expect((error as Error).name).toBe("AuthenticationRequiredError");
  });
});
