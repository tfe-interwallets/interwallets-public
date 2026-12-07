import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Proveedores' };

export default function Page() {
  return <ScreenPlaceholder id="P-09" title="Proveedores" path="/proveedores" />;
}
