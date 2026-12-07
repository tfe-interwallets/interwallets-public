import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Trazabilidad' };

export default function Page() {
  return <ScreenPlaceholder id="C-04" title="Trazabilidad" path="/consola/trazabilidad" />;
}
