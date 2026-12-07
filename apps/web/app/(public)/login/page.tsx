import Image from "next/image";
import { ViewTransition } from "react";
import { cn } from "@/lib/utils";
import { AccessForm } from "./_components/access-form";
import { AccessCarousel } from "./_components/access-carousel";
import "./login-layout.css";

export const metadata = { title: "Acceso · Interwallets" };

export default function LoginPage() {
  return (
    <ViewTransition exit="PageTransition">
      <div className="grid min-h-svh place-items-center">
        <main className="LoginLayout">
          <header className="row-start-1 w-fit lg:col-start-1 lg:mx-(--content-inset) lg:mt-7.5">
            <Image
              src="/brand/03-access-wordmark.svg"
              alt="Interwallets"
              width={150}
              height={32}
              priority
              className="h-8 w-37.5 origin-top-left min-[90rem]:scale-[1.125]"
            />
          </header>

          <AccessForm />
          <AccessCarousel />

          <footer
            className={cn(
              "row-start-3 flex min-h-5 items-center justify-between gap-3 text-xs font-medium text-muted-foreground",
              "md:max-lg:row-start-4 md:max-lg:self-end lg:col-start-1 lg:mx-(--content-inset) lg:mb-2.5",
            )}
          >
            <span>© 2026 Interwallets</span>
            <span>Datos simulados</span>
          </footer>
        </main>
      </div>
    </ViewTransition>
  );
}
