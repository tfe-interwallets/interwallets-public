import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Resultado: se perdió la conexión' };

export default function Page() {
  return (
    <ScreenPlaceholder
      id="P-06"
      title="Resultado: se perdió la conexión"
      path="/transferir/resultado/conexion-perdida"
    />
  );
}
