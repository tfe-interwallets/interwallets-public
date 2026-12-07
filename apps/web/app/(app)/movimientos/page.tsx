import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Movimientos' };

export default function Page() {
  return <ScreenPlaceholder id="P-05" title="Movimientos" path="/movimientos" />;
}
