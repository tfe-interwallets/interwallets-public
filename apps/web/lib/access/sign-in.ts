"use server";

import { safeReturn } from "./step-up";
import { signIn } from "@/lib/access/auth";
import {
  demoSessionCookie,
  demoSessionEndpoint,
  type Credentials,
  type SignInResult,
} from "./session";

export async function verifyWithKeycloak(returnPath: string) {
  await signIn(
    "keycloak",
    { redirectTo: safeReturn(returnPath) },
    {
      acr_values: "2",
      prompt: "login",
      max_age: "0",
    },
  );
}

export async function signInWithKeycloak() {
  if (process.env.TRANSFER_INTEGRATED === "true") {
    await signIn("keycloak", { redirectTo: "/balances" }, { acr_values: "2" });
    return;
  }
  await signIn("keycloak", { redirectTo: "/balances" });
}
/*
 * [MOCK-DEMO-INACTIVO] Integración 1 — código muerto: el login real es `signInWithKeycloak`.
 * Se conserva (no borrar) junto con el handler MSW `mocks/handlers/access.ts`.
 */
export async function signIn_mock(
  credentials: Credentials,
): Promise<SignInResult> {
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
