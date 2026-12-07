import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Paso 2, enviando (sin doble envío)' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="P-06"
      title="Paso 2, enviando (sin doble envío)"
      path="/transferir/confirmar/enviando"
    />
  );
}
