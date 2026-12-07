import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Vincular, paso 2 (consentimiento informado)' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="P-10"
      title="Vincular, paso 2 (consentimiento informado)"
      path="/proveedores/vincular/paso-2"
    />
  );
}
