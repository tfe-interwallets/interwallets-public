import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Vincular, paso 1 (proveedor)' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="P-10"
      title="Vincular, paso 1 (proveedor)"
      path="/proveedores/vincular/paso-1"
    />
  );
}
