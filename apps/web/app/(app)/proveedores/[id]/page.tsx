import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Detalle de proveedor, consentimiento por vencer' };

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <ScreenPlaceholder
      id="P-11"
      title="Detalle de proveedor, consentimiento por vencer"
      path={`/proveedores/${id}`}
    />
  );
}
