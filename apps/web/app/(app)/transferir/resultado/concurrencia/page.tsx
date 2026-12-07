import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Resultado: rechazada por concurrencia' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="P-06"
      title="Resultado: rechazada por concurrencia"
      path="/transferir/resultado/concurrencia"
    />
  );
}
