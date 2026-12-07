import type { ReactNode } from 'react';
import { BottomNav } from './BottomNav';
import { Sidebar } from './Sidebar';
import { TopBar } from './TopBar';

export function AppShell({ children }: { children: ReactNode }) {
  return (
    <>
      <a className="skip-link" href="#contenido">Saltar al contenido</a>
      <div className="app-shell">
        <Sidebar />
        <div className="main-column">
          <TopBar />
          <main id="contenido" className="page-content" tabIndex={-1}>
            {children}
          </main>
        </div>
        <BottomNav />
      </div>
    </>
  );
}
