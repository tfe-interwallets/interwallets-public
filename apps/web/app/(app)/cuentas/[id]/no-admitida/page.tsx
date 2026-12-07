import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Detalle de cuenta, función no admitida' };

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <ScreenPlaceholder
      id="P-04"
      title="Detalle de cuenta, función no admitida"
      path={`/cuentas/${id}/no-admitida`}
    />
  );
}
