import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Resultado: completada' };

export default function Page() {
  return <ScreenPlaceholder id="P-06" title="Resultado: completada" path="/transferir/resultado/completada" />;
}
