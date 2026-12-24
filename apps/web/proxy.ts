import { NextResponse, type NextRequest } from "next/server";
import {
  buildAuthPagesContentSecurityPolicy,
  buildContentSecurityPolicy,
  createNonce,
} from "@/lib/server/content-security-policy";

/**
 * Adds a Content Security Policy to every HTML response (ZAP 10038). For the app's pages, Next.js
 * extracts the per-request nonce from the request's CSP header while rendering, so it goes on the
 * request and on the response. Auth.js's own pages get a static policy without scripts. See
 * lib/server/content-security-policy.ts.
 */
export function proxy(request: NextRequest) {
  const authIssuer = process.env.AUTH_KEYCLOAK_ISSUER;

  if (request.nextUrl.pathname.startsWith("/api/auth/")) {
    const response = NextResponse.next();
    response.headers.set(
      "Content-Security-Policy",
      buildAuthPagesContentSecurityPolicy({ authIssuer }),
    );
    return response;
  }

  const nonce = createNonce();
  const policy = buildContentSecurityPolicy({
    nonce,
    development: process.env.NODE_ENV === "development",
    authIssuer,
  });

  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("x-nonce", nonce);
  requestHeaders.set("Content-Security-Policy", policy);

  const response = NextResponse.next({ request: { headers: requestHeaders } });
  response.headers.set("Content-Security-Policy", policy);
  return response;
}

export const config = {
  matcher: [
    /*
     * Every HTML response except the API routes and Next's hashed static files and image
     * optimizer. Paths with an extension stay in: a missing /robots.txt answers Next's 404 page,
     * which also needs the policy. Router prefetches are skipped.
     */
    {
      source: "/((?!api/|_next/static|_next/image).*)",
      missing: [
        { type: "header", key: "next-router-prefetch" },
        { type: "header", key: "purpose", value: "prefetch" },
      ],
    },
    // Auth.js renders its error and sign-out pages as HTML. The BFF only answers JSON.
    "/api/auth/:path*",
  ],
};
