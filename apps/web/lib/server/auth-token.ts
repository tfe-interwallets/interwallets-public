import { getToken } from "next-auth/jwt";
import { isSessionActive } from "@/lib/access/session-policy";

export class AuthenticationRequiredError extends Error {
  constructor() {
    super("Authentication required");
    this.name = "AuthenticationRequiredError";
  }
}

/**
 * Keycloak access token of the current user, for the BFF to call the gateway. Server-only.
 *
 * [BUG corregido] Integración 1: this used to read a non-enumerable `__serverAuth` property from
 * `auth()`. In NextAuth v5, `auth()` resolves the session through an internal `Response.json()`, so that
 * property never survives and every BFF call answered 401. The token is now read by decrypting the
 * session cookie (the JWT written by the `jwt` callback in lib/access/auth.ts) with `AUTH_SECRET`.
 * The access token never reaches the browser.
 */
export async function getServerAccessToken(request: Request) {
  const token = await getToken({
    req: request,
    secret: process.env.AUTH_SECRET,
    // Same rule Auth.js uses to name the cookie (`__Secure-` prefix only over https).
    secureCookie: (process.env.AUTH_URL ?? request.url).startsWith("https://"),
  });

  const accessToken =
    typeof token?.accessToken === "string" ? token.accessToken : undefined;
  if (
    !accessToken ||
    !isSessionActive({
      userId: token?.sub,
      accessTokenExpiresAt:
        typeof token?.accessTokenExpiresAt === "number"
          ? token.accessTokenExpiresAt
          : undefined,
      error: typeof token?.error === "string" ? token.error : undefined,
    })
  ) {
    throw new AuthenticationRequiredError();
  }

  return accessToken;
}
