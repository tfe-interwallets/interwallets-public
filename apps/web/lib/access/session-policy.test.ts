import { describe, expect, it } from "vitest";
import { isSessionActive } from "./session-policy";

describe("session policy", () => {
  it("accepts a session with a future access-token expiration", () => {
    expect(
      isSessionActive({ userId: "user-1", accessTokenExpiresAt: 1_001 }, 1_000),
    ).toBe(true);
  });

  it("rejects an expired access token", () => {
    expect(
      isSessionActive({ userId: "user-1", accessTokenExpiresAt: 1_000 }, 1_000),
    ).toBe(false);
  });

  it("rejects a session with an authentication error", () => {
    expect(
      isSessionActive(
        {
          userId: "user-1",
          accessTokenExpiresAt: 2_000,
          error: "RefreshAccessTokenError",
        },
        1_000,
      ),
    ).toBe(false);
  });
});
