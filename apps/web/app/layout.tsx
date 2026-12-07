import type { Metadata } from 'next';
import type { ReactNode } from 'react';
import { Instrument_Sans, Newsreader } from 'next/font/google';
import { AppProviders } from './providers';
import './globals.css';

const sans = Instrument_Sans({
  subsets: ['latin'],
  weight: ['400', '500', '600', '700'],
  variable: '--font-sans',
  display: 'swap',
});

const serif = Newsreader({
  subsets: ['latin'],
  weight: ['500', '600'],
  variable: '--font-serif',
  display: 'swap',
});

export const metadata: Metadata = {
  title: { default: 'InterWallets', template: '%s | InterWallets' },
  description: 'Prototipo de integración de billeteras virtuales',
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="es-AR" data-theme="light" className={`${sans.variable} ${serif.variable}`}>
      <body><AppProviders>{children}</AppProviders></body>
    </html>
  );
}
