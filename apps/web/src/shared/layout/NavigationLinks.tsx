'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { navigationItems } from './navigation';

export type NavigationVariant = 'sidebar' | 'bottom';

interface NavigationLinksProps {
  variant: NavigationVariant;
}

export function NavigationLinks({ variant }: NavigationLinksProps) {
  const pathname = usePathname();

  return (
    <>
      {navigationItems.map(({ label, path, icon }) => {
        const active = pathname === path || pathname.startsWith(`${path}/`);
        return (
          <Link
            key={path}
            href={path}
            className={`nav-link nav-link-${variant}`}
            aria-label={label}
            aria-current={active ? 'page' : undefined}
          >
            <span className="nav-icon" aria-hidden="true">{icon}</span>
            <span className="nav-label">{label}</span>
          </Link>
        );
      })}
    </>
  );
}
