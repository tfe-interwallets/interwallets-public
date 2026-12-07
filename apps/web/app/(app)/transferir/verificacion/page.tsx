import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Verificación reforzada' };

export default function Page() {
  return <ScreenPlaceholder id="O-01" title="Verificación reforzada" path="/transferir/verificacion" />;
}
