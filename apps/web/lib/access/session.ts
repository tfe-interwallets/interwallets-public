// [MOCK-DEMO-INACTIVO] Integración 1 — demo session cookie/endpoint used only by `signIn_mock`
// (dead code: login is Keycloak via `signInWithKeycloak`). Kept on purpose.
export const demoSessionCookie = "iw-demo-session";
export const demoNotificationCookie = "iw-demo-notification";
export const demoSessionEndpoint = "/api/demo/session";
export type Credentials = { email: string; password: string };
export type SignInResult =
  | { status: "success" }
  | { status: "invalid-credentials" }
  | { status: "unavailable" };
