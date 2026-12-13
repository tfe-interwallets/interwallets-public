import { LogIn, TriangleAlert } from "lucide-react";

import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { signInWithKeycloak } from "@/lib/access/sign-in";

export function AccessForm() {
  return (
    <div className="LoginLayout-form">
      {/* Aviso visible: prototipo académico. Se mantiene también para evitar
          que el dominio sea marcado como phishing por error. */}
      <Alert
        role="note"
        className="mb-6 border-warning/40 bg-accent text-accent-foreground"
      >
        <TriangleAlert aria-hidden />
        <AlertTitle>Prototipo académico</AlertTitle>
        <AlertDescription className="text-accent-foreground/90">
          Datos ficticios. No ingreses credenciales reales.
        </AlertDescription>
      </Alert>
      <form
        action={signInWithKeycloak}
        aria-labelledby="access-title"
      >
        <div className="flex flex-col gap-2">
          <h1
            id="access-title"
            className="text-[34px] leading-11 font-semibold tracking-[-1.6px] md:text-[40px] md:leading-13 lg:text-[44px] lg:leading-14.25"
          >
            Iniciá sesión
          </h1>
          <p className="text-[15px] leading-4.75 text-muted-foreground md:text-base md:leading-5.25">
            Continuá de forma segura con InterWallets.
          </p>
        </div>
        <Button
          type="submit"
          className="h-12.5 w-full gap-2.25 rounded-full border-0 text-[15px] font-semibold"
        >
          <LogIn aria-hidden className="size-4" />
          Ingresar con Keycloak
        </Button>
      </form>
    </div>
  );
}
