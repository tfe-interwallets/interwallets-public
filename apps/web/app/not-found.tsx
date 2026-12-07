import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Error 404' };

export default function NotFound() {
  return <ScreenPlaceholder id="P-13" title="Error 404" path="/error/404" />;
}
