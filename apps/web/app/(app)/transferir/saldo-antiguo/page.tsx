import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Paso 1, saldo antiguo' };

export default function Page() {
  return <ScreenPlaceholder id="P-06" title="Paso 1, saldo antiguo" path="/transferir/saldo-antiguo" />;
}
