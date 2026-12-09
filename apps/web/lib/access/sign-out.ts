"use server";

import { cookies } from "next/headers";
import { signOut as keycloakSignOut } from "@/lib/access/auth";
import { demoNotificationCookie } from "./session";

export async function signOut() {
  const jar = await cookies();
  jar.delete(demoNotificationCookie);
  await keycloakSignOut({ redirectTo: "/api/auth/keycloak-logout" });
}
