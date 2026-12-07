import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Estados globales (403, 404, 429, 500)' };

export default function Page() {
  return <ScreenPlaceholder id="P-13" title="Estados globales (403, 404, 429, 500)" path="/error" />;
}
