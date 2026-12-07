import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Nueva transferencia, paso 1' };

export default function Page() {
  return <ScreenPlaceholder id="P-06" title="Nueva transferencia, paso 1" path="/transferir" />;
}
