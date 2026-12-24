import { ViewTransition } from "react";
import { auth } from "@/lib/access/auth";
import { AccountAvatar } from "../_components/account-avatar";
import { PageHeading } from "../_components/page-heading";

export const metadata = { title: "Mi perfil · Interwallets" };

export default async function ProfilePage() {
  // [MOCK-DEMO-INACTIVO] Hard Front: nombre fijo «Lucía Torres» y «Cuenta de prueba».
  // Ahora muestra los datos de la sesión de Keycloak, igual que el menú de perfil del encabezado.
  const session = await auth();
  const name = session?.user?.name ?? session?.user?.email ?? "Usuario";
  const email = session?.user?.email ?? "Cuenta de InterWallets";

  return (
    <ViewTransition enter="PageTransition">
      <section className="flex flex-col gap-4 md:gap-5">
        <PageHeading>Mi perfil</PageHeading>
        <div className="flex max-w-145.5 items-center gap-3.5 rounded-[20px] bg-card p-5 md:gap-5 md:p-7">
          <AccountAvatar
            className="size-14 text-[19px] md:size-18 md:text-2xl"
            name={name}
          />
          <div className="space-y-1.25">
            <h2 className="text-[22px] font-semibold md:text-[27px]">{name}</h2>
            <p className="text-sm text-muted-foreground">{email}</p>
          </div>
        </div>
      </section>
    </ViewTransition>
  );
}
