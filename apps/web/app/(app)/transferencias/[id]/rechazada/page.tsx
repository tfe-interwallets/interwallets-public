import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Transferencia rechazada' };

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <ScreenPlaceholder
      id="P-07"
      title="Transferencia rechazada"
      path={`/transferencias/${id}/rechazada`}
    />
  );
}
