export const demoSessionCookie = "iw-demo-session";
export const demoNotificationCookie = "iw-demo-notification";
export const demoSessionEndpoint = "/api/demo/session";
export type Credentials = { email: string; password: string };
export type SignInResult =
  | { status: "success" }
  | { status: "invalid-credentials" }
  | { status: "unavailable" };
