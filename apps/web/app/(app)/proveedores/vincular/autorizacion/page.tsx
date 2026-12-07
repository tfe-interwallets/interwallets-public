import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Autorización simulada del proveedor (dos variantes)' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="O-06"
      title="Autorización simulada del proveedor (dos variantes)"
      path="/proveedores/vincular/autorizacion"
    />
  );
}
