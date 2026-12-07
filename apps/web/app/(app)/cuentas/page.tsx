import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Cuentas y saldos' };

export default function Page() {
  return <ScreenPlaceholder id="P-03" title="Cuentas y saldos" path="/cuentas" />;
}
