// TODO: check validity (added quick to pass SonarQube Quality Gate check).
import { afterEach, describe, expect, it, vi } from "vitest";
import { GET } from "./route";

afterEach(() => vi.unstubAllEnvs());

describe("Keycloak logout route", () => {
  it("redirects to the Keycloak logout endpoint with the client and return URL", async () => {
    vi.stubEnv("AUTH_KEYCLOAK_ISSUER", "https://idp.example/realms/iw");
    vi.stubEnv("AUTH_KEYCLOAK_ID", "web");
    vi.stubEnv("AUTH_URL", "https://app.example");

    const response = await GET();
    const location = new URL(response.headers.get("location") ?? "");

    expect(response.status).toBe(307);
    expect(location.origin + location.pathname).toBe(
      "https://idp.example/realms/iw/protocol/openid-connect/logout",
    );
    expect(location.searchParams.get("client_id")).toBe("web");
    expect(location.searchParams.get("post_logout_redirect_uri")).toBe(
      "https://app.example/login",
    );
  });

  it("falls back to the local login page when Keycloak is not configured", async () => {
    vi.stubEnv("AUTH_KEYCLOAK_ISSUER", "");
    vi.stubEnv("AUTH_KEYCLOAK_ID", "");
    vi.stubEnv("AUTH_URL", undefined as unknown as string);

    const response = await GET();

    expect(response.headers.get("location")).toBe(
      "http://localhost:3000/login",
    );
  });
});
