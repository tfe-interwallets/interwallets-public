import NextAuth from "next-auth";
import Keycloak from "next-auth/providers/keycloak";
import { SESSION_MAX_AGE_SECONDS } from "./session-policy";

const REFRESH_WINDOW_SECONDS = 60;

type RefreshableToken = {
  accessToken?: string;
  refreshToken?: string;
  accessTokenExpiresAt?: number;
  idToken?: string;
  error?: "RefreshAccessTokenError";
};

type KeycloakRefreshResponse = {
  access_token?: string;
  refresh_token?: string;
  expires_in?: number;
  id_token?: string;
};

async function refreshAccessToken(token: RefreshableToken) {
  const issuer = process.env.AUTH_KEYCLOAK_ISSUER;
  const clientId = process.env.AUTH_KEYCLOAK_ID;
  const clientSecret = process.env.AUTH_KEYCLOAK_SECRET;

  if (!issuer || !clientId || !clientSecret || !token.refreshToken) {
    return { ...token, error: "RefreshAccessTokenError" as const };
  }

  try {
    const response = await fetch(
      `${issuer.replace(/\/$/, "")}/protocol/openid-connect/token`,
      {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({
          client_id: clientId,
          client_secret: clientSecret,
          grant_type: "refresh_token",
          refresh_token: token.refreshToken,
        }),
        cache: "no-store",
      },
    );

    if (!response.ok) throw new Error("Keycloak refresh failed");
    const refreshed = (await response.json()) as KeycloakRefreshResponse;
    if (!refreshed.access_token || !refreshed.expires_in) {
      throw new Error("Keycloak returned an incomplete token");
    }

    return {
      ...token,
      accessToken: refreshed.access_token,
      refreshToken: refreshed.refresh_token ?? token.refreshToken,
      accessTokenExpiresAt:
        Math.floor(Date.now() / 1000) + refreshed.expires_in,
      idToken: refreshed.id_token ?? token.idToken,
      error: undefined,
    };
  } catch {
    return {
      ...token,
      accessToken: undefined,
      error: "RefreshAccessTokenError" as const,
    };
  }
}

export const { handlers, auth, signIn, signOut } = NextAuth({
  providers: [Keycloak],
  session: {
    strategy: "jwt",
    maxAge: SESSION_MAX_AGE_SECONDS,
  },
  pages: {
    signIn: "/login",
  },
  callbacks: {
    async jwt({ token, account }) {
      const current = token as RefreshableToken;
      if (account?.provider === "keycloak") {
        token.accessToken = account.access_token;
        token.refreshToken = account.refresh_token;
        token.accessTokenExpiresAt = account.expires_at;
        token.idToken = account.id_token;
        token.error = undefined;
      } else if (
        current.accessTokenExpiresAt &&
        current.accessTokenExpiresAt >
          Math.floor(Date.now() / 1000) + REFRESH_WINDOW_SECONDS
      ) {
        return token;
      } else if (current.refreshToken) {
        return refreshAccessToken(current);
      }

      return token;
    },
    async session({ session, token }) {
      if (session.user) {
        session.user.id = token.sub ?? "";
      }
      // Not a secret: lets the browser (lib/bff.ts) and the private layout tell a session whose
      // Keycloak refresh failed from a valid one, and log the user out.
      if (token.error) {
        Object.assign(session, { error: token.error });
      }

      // This property is deliberately non-enumerable so it is omitted from the JSON session sent to
      // the browser. NOTE (Integración 1): NextAuth v5 `auth()` also goes through JSON, so it does NOT
      // survive there either; the BFF reads the access token from the encrypted cookie instead
      // (lib/server/auth-token.ts).
      Object.defineProperty(session, "__serverAuth", {
        configurable: true,
        enumerable: false,
        value: {
          accessToken: token.accessToken,
          accessTokenExpiresAt: token.accessTokenExpiresAt,
          error: token.error,
        },
      });

      return session;
    },
  },
});
