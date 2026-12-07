import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Mi cuenta' };

export default function Page() {
  return <ScreenPlaceholder id="P-14" title="Mi cuenta" path="/mi-cuenta" />;
}
