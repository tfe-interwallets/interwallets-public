import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Escenarios y fallos' };

export default function Page() {
  return <ScreenPlaceholder id="C-01" title="Escenarios y fallos" path="/consola/escenarios" />;
}
