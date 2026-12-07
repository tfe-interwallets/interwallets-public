import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Sesión expirada o cerrada' };

export default function Page() {
  return <ScreenPlaceholder id="O-05" title="Sesión expirada o cerrada" path="/sesion-expirada" />;
}
