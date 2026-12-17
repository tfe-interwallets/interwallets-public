import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import type { ReactNode } from "react";
import { auth } from "@/lib/access/auth";
import { demoNotificationCookie } from "@/lib/access/session";
import { cn } from "@/lib/utils";
import { PrivateHeader } from "./_components/private-header";

export default async function PrivateLayout({
  children,
}: {
  children: ReactNode;
}) {
  const session = await auth();
  // A session whose Keycloak refresh failed (`error`) is no longer usable: the BFF would answer 401.
  if (!session?.user || (session as { error?: string }).error) {
    redirect("/login");
  }
  const jar = await cookies();

  return (
    <div
      id="private-shell"
      className={cn(
        "mx-auto flex min-h-svh w-[calc(100%-2rem)] max-w-296 flex-col py-4",
        "md:w-[calc(100%-4rem)] md:pt-6 lg:w-7/8 min-[90rem]:pt-7",
      )}
    >
      <a
        href="#main-content"
        className="sr-only z-10 rounded-lg bg-card text-link focus:not-sr-only focus:absolute focus:p-3"
      >
        Saltar al contenido
      </a>
      <PrivateHeader
        notificationRead={jar.get(demoNotificationCookie)?.value === "read"}
        userName={session.user.name ?? session.user.email ?? "Usuario"}
        userEmail={session.user.email ?? "Sesión de Keycloak"}
      />
      <main
        id="main-content"
        tabIndex={-1}
        className="mt-5 mb-6 flex-1 md:mt-6 lg:mt-7.25 min-[90rem]:mt-8"
      >
        {children}
      </main>
      <footer className="flex min-h-5 items-center justify-between gap-3 text-xs font-medium text-muted-foreground">
        <span>© 2026 Interwallets</span>
        <span>Datos simulados</span>
      </footer>
    </div>
  );
}
