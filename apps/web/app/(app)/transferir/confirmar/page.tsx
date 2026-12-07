import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Paso 2, revisión y confirmación' };

export default function Page() {
  return <ScreenPlaceholder id="P-06" title="Paso 2, revisión y confirmación" path="/transferir/confirmar" />;
}
