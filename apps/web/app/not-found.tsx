import Link from "next/link";
import { buttonVariants } from "@/components/ui/button";
import {
  Empty,
  EmptyContent,
  EmptyDescription,
  EmptyHeader,
  EmptyTitle,
} from "@/components/ui/empty";

export const metadata = { title: "Página no encontrada · Interwallets" };

/**
 * Replaces Next's default 404, which renders an inline `<style>` without the CSP nonce and is
 * blocked by `style-src` (proxy.ts). This page only uses the app's stylesheet.
 */
export default function NotFound() {
  return (
    <main className="grid min-h-svh place-items-center p-4">
      <Empty>
        <EmptyHeader>
          <EmptyTitle>Página no encontrada</EmptyTitle>
          <EmptyDescription>
            La dirección no existe o ya no está disponible.
          </EmptyDescription>
        </EmptyHeader>
        <EmptyContent>
          <Link href="/login" className={buttonVariants()}>
            Ir al inicio
          </Link>
        </EmptyContent>
      </Empty>
    </main>
  );
}
