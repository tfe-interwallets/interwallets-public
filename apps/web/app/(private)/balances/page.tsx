import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { ViewTransition } from "react";
import { demoSessionCookie } from "@/lib/access/session";
import { BalanceHeading } from "./balance-heading";

export const metadata = { title: "Saldos · Interwallets" };

export default async function BalancesPage() {
  const session = (await cookies()).get(demoSessionCookie);

  if (session?.value !== "active") {
    redirect("/login");
  }

  return (
    <ViewTransition enter="PageTransition">
      <main className="p-6 md:p-12">
        <BalanceHeading />
      </main>
    </ViewTransition>
  );
}
