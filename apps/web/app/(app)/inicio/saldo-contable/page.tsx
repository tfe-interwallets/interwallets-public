import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Inicio, saldo contable' };

export default function Page() {
  return <ScreenPlaceholder id="P-02" title="Inicio, saldo contable" path="/inicio/saldo-contable" />;
}
