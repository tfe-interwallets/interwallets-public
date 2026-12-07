import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Error 429' };

export default function Page() {
  return <ScreenPlaceholder id="P-13" title="Error 429" path="/error/429" />;
}
