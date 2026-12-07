import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Resultado: pendiente de verificación' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="P-06"
      title="Resultado: pendiente de verificación"
      path="/transferir/resultado/pendiente"
    />
  );
}
