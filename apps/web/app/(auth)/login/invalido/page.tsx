import type { Metadata } from 'next';
import { ScreenPlaceholder } from '@/shared/ui/ScreenPlaceholder';

export const metadata: Metadata = { title: 'Login, credenciales inválidas' };

export default function Page() {
  return <ScreenPlaceholder id="P-01" title="Login, credenciales inválidas" path="/login/invalido" />;
}
