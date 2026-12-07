"use server";

import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { demoNotificationCookie, demoSessionCookie } from "./session";

export async function signOut() {
  const jar = await cookies();
  jar.delete(demoSessionCookie);
  jar.delete(demoNotificationCookie);
  redirect("/login");
}
