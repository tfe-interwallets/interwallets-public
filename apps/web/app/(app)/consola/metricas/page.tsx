import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Métricas' };

export default function Page() {
  return <ScreenPlaceholder id="C-05" title="Métricas" path="/consola/metricas" />;
}
