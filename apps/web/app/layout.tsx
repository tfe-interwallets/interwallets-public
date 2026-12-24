import type { Metadata } from "next";
import { connection } from "next/server";
import type { ReactNode } from "react";
import "./globals.css";

export const metadata: Metadata = {
  title: "Interwallets",
  description: "Prototipo de integración de billeteras virtuales",
};

export default async function RootLayout({
  children,
}: {
  children: ReactNode;
}) {
  // The CSP nonce from proxy.ts exists only per request: a page prerendered at build time would
  // ship scripts without it and the browser would block them. Render every page on request.
  await connection();
  return (
    <html lang="es">
      <body className="relative">{children}</body>
    </html>
  );
}
