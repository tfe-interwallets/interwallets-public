import type { AnchorHTMLAttributes, ReactNode } from 'react';
import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { NavigationLinks } from './NavigationLinks';
import { navigationItems } from './navigation';

const { state } = vi.hoisted(() => ({ state: { pathname: '/' } }));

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

describe('NavigationLinks', () => {
  it('renders every navigation item with its destination', () => {
    state.pathname = '/inicio';
    render(<NavigationLinks variant="sidebar" />);

    for (const item of navigationItems) {
      expect(screen.getByRole('link', { name: item.label })).toHaveAttribute('href', item.path);
    }
  });

  it('keeps the parent item active on nested routes', () => {
    state.pathname = '/inicio/saldo-contable';
    render(<NavigationLinks variant="bottom" />);

    expect(screen.getByRole('link', { name: 'Inicio' })).toHaveAttribute('aria-current', 'page');
    expect(screen.getByRole('link', { name: 'Cuentas' })).not.toHaveAttribute('aria-current');
  });
});
