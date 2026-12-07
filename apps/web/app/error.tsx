'use client';

import { ErrorFallback } from '@/shared/ui/ErrorFallback';

export default function GlobalError(props: { error: Error & { digest?: string }; reset: () => void }) {
  return <ErrorFallback {...props} />;
}
