import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Login' };

export default function Page() {
  return <ScreenPlaceholder id="P-01" title="Login" path="/login" />;
}
