'use client';

import { ErrorFallback } from '@/shared/ui/ErrorFallback';

export default function AppError(props: { error: Error & { digest?: string }; reset: () => void }) {
  return <ErrorFallback {...props} />;
}
