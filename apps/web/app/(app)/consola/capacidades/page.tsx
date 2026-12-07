import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Capacidades y autorización' };

export default function Page() {
  return <ScreenPlaceholder id="C-03" title="Capacidades y autorización" path="/consola/capacidades" />;
}
