import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Renovar consentimiento' };

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <ScreenPlaceholder id="O-03" title="Renovar consentimiento" path={`/proveedores/${id}/renovar`} />
  );
}
