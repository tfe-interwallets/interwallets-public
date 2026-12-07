import type { ReactNode } from 'react';

export interface ScreenPlaceholderProps {
  id: string;
  title: string;
  path: string;
}

export function ScreenPlaceholder({ id, title, path }: ScreenPlaceholderProps) {
  return (
    <section className="placeholder-card" aria-labelledby="screen-title">
      <span className="screen-badge">{id}</span>
      <h1 id="screen-title">{title}</h1>
      <code>{path}</code>
    </section>
  );
}

export function Card({ children }: { children: ReactNode }) {
  return <section className="card">{children}</section>;
}

export function Button({ children, href }: { children: ReactNode; href: string }) {
  return <a className="button button-primary" href={href}>{children}</a>;
}
