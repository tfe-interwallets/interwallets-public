import { NextResponse } from "next/server";

export async function GET() {
  const issuer = process.env.AUTH_KEYCLOAK_ISSUER;
  const clientId = process.env.AUTH_KEYCLOAK_ID;
  const appUrl = process.env.AUTH_URL ?? "http://localhost:3000";

  if (!issuer || !clientId) {
    return NextResponse.redirect(new URL("/login", appUrl));
  }

  const logoutUrl = new URL(`${issuer}/protocol/openid-connect/logout`);
  logoutUrl.searchParams.set("client_id", clientId);
  logoutUrl.searchParams.set("post_logout_redirect_uri", `${appUrl}/login`);
  return NextResponse.redirect(logoutUrl);
}
