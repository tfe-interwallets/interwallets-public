import Image from "next/image";
import { cn } from "@/lib/utils";
import { PrimaryNavigation } from "./primary-navigation";
// [MOCK-DEMO-INACTIVO] Notificaciones de demo (Hard Front): datos fijos que no salen de la API.
// 4.1.4.6 del TFM deja las notificaciones fuera del alcance. Para volver a mostrarlas, descomentá
// este import y el <NotificationMenu> del encabezado.
// import { NotificationMenu } from "./notification-menu";
import { ProfileMenu, ProfilePreview } from "./profile-menu";

export function PrivateHeader({
  // notificationRead: lo usa el <NotificationMenu> inactivo; la prop se conserva para reactivarlo.
  examplePath,
  userName,
  userEmail,
}: {
  notificationRead: boolean;
  examplePath?: string;
  userName?: string;
  userEmail?: string;
}) {
  return (
    <header
      className={cn(
        "grid grid-cols-[1fr_auto] items-center gap-y-1 rounded-3xl bg-card px-2 pt-1.5 pb-2",
        "md:rounded-[28px] md:px-3 md:pb-2.25 lg:flex lg:h-18 lg:justify-between lg:gap-3 lg:rounded-full lg:px-5.5 lg:py-0",
      )}
    >
      <Image
        src="/brand/03-access-wordmark.svg"
        alt="Interwallets"
        loading="eager"
        width={150}
        height={32}
        className="ms-0.5 h-auto w-31.75 md:w-37.5 lg:ms-0"
      />
      <PrimaryNavigation examplePath={examplePath} />
      <div className="col-start-2 row-start-1 me-0.5 flex h-12 items-center gap-1 md:gap-1.75 lg:me-0">
        {/* [MOCK-DEMO-INACTIVO] <NotificationMenu initiallyRead={notificationRead} /> */}
        {examplePath ? (
          <ProfilePreview />
        ) : (
          <ProfileMenu
            userName={userName ?? "Usuario"}
            userEmail={userEmail ?? ""}
          />
        )}
      </div>
    </header>
  );
}
