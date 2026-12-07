import { notFound } from 'next/navigation';
import type { ReactNode } from 'react';

const isConsoleEnabled =
  process.env.NODE_ENV !== 'production' || process.env.ENABLE_EVAL_CONSOLE === 'true';

export default function ConsoleLayout({ children }: { children: ReactNode }) {
  if (!isConsoleEnabled) notFound();
  return <>{children}</>;
}
