import type { AnchorHTMLAttributes, ReactNode } from 'react';
import { describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import { AppShell } from './AppShell';
import { navigationItems } from './navigation';

const { state } = vi.hoisted(() => ({ state: { pathname: '/inicio' } }));

vi.mock('next/navigation', () => ({ usePathname: () => state.pathname }));
vi.mock('next/link', () => ({
  default: ({
    href,
    children,
    ...rest
  }: AnchorHTMLAttributes<HTMLAnchorElement> & { href: string; children: ReactNode }) => (
    <a href={href} {...rest}>
      {children}
    </a>
  ),
}));

function renderShell() {
  return render(
    <AppShell>
      <p>Contenido de la pantalla</p>
    </AppShell>,
  );
}

describe('AppShell', () => {
  it('renders the sidebar navigation, transfer CTA and user card', () => {
    const { container } = renderShell();
    const sidebar = container.querySelector('.sidebar') as HTMLElement;

    expect(sidebar).not.toBeNull();
    expect(within(sidebar).getAllByRole('link')).toHaveLength(navigationItems.length + 1);
    for (const item of navigationItems) {
      expect(within(sidebar).getByRole('link', { name: item.label })).toHaveAttribute('href', item.path);
    }
    expect(within(sidebar).getByRole('link', { name: 'Transferir ⇄' })).toHaveAttribute('href', '/transferir');
    expect(within(sidebar).getByText('Lucía Fernández')).toBeInTheDocument();
    expect(within(sidebar).getByText('Usuario')).toBeInTheDocument();
  });

  it('renders the mobile bottom navigation', () => {
    const { container } = renderShell();
    const bottomNav = container.querySelector('.bottom-nav') as HTMLElement;

    expect(bottomNav).not.toBeNull();
    expect(within(bottomNav).getAllByRole('link')).toHaveLength(navigationItems.length);
  });

  it('keeps the parent item active on nested routes', () => {
    state.pathname = '/inicio/saldo-contable';
    renderShell();

    for (const link of screen.getAllByRole('link', { name: 'Inicio' })) {
      expect(link).toHaveAttribute('aria-current', 'page');
    }
  });

  it('renders the routed children content', () => {
    renderShell();

    expect(screen.getByText('Contenido de la pantalla')).toBeInTheDocument();
  });
});
