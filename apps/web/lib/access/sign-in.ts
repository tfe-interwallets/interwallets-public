import {
  demoSessionCookie,
  demoSessionEndpoint,
  type Credentials,
  type SignInResult,
} from "./session";

export async function signIn(credentials: Credentials): Promise<SignInResult> {
  try {
    const { startDemoWorker } = await import("#demo-worker");
    await startDemoWorker();

    const response = await fetch(demoSessionEndpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(credentials),
      redirect: "error",
    });
    if (response.status === 401) {
      return { status: "invalid-credentials" };
    }

    if (
      response.status !== 200 ||
      (await response.json()).status !== "success"
    ) {
      return { status: "unavailable" };
    }

    const session = `${demoSessionCookie}=active`;
    const secure = location.protocol === "https:" ? "; Secure" : "";
    document.cookie = `${session}; Path=/; SameSite=Lax${secure}`;

    return document.cookie.split("; ").includes(session)
      ? { status: "success" }
      : { status: "unavailable" };
  } catch {
    return { status: "unavailable" };
  }
}
