import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Más' };

export default function Page() {
  return <ScreenPlaceholder id="P-12" title="Más" path="/mas" />;
}
