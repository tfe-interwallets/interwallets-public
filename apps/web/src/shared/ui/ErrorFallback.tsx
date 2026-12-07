'use client';

interface ErrorFallbackProps {
  error: Error & { digest?: string };
  reset: () => void;
}

export function ErrorFallback({ reset }: ErrorFallbackProps) {
  return (
    <section className="placeholder-card" aria-labelledby="screen-title">
      <span className="screen-badge">P-13</span>
      <h1 id="screen-title">Error 500</h1>
      <p>Ocurrió un error inesperado. Volvé a intentarlo.</p>
      <button type="button" className="button button-primary" onClick={() => reset()}>
        Reintentar
      </button>
    </section>
  );
}
