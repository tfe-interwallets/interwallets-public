import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Transferencia pendiente de verificación' };

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <ScreenPlaceholder
      id="P-07"
      title="Transferencia pendiente de verificación"
      path={`/transferencias/${id}/pendiente`}
    />
  );
}
