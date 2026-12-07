import type { Metadata } from 'next';
import TestComponentsQuick from '@/features/home/TestComponentsQuick';

export const metadata: Metadata = { title: 'Inicio' };

export default function Page() {
  return <TestComponentsQuick />;
}
