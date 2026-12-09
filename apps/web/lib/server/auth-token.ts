import { auth } from "@/lib/access/auth";

type ServerAuth = {
  accessToken?: string;
  accessTokenExpiresAt?: number;
  error?: string;
};

export class AuthenticationRequiredError extends Error {
  constructor() {
    super("Authentication required");
    this.name = "AuthenticationRequiredError";
  }
}

export async function getServerAccessToken() {
  const session = await auth();
  const serverAuth = (session as typeof session & { __serverAuth?: ServerAuth })
    ?.__serverAuth;

  if (
    !session?.user ||
    !serverAuth?.accessToken ||
    serverAuth.error ||
    typeof serverAuth.accessTokenExpiresAt !== "number" ||
    serverAuth.accessTokenExpiresAt <= Math.floor(Date.now() / 1000)
  ) {
    throw new AuthenticationRequiredError();
  }

  return serverAuth.accessToken;
}
