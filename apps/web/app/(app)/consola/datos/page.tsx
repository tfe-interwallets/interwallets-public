import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Datos sintéticos' };

export default function Page() {
  return <ScreenPlaceholder id="C-02" title="Datos sintéticos" path="/consola/datos" />;
}
