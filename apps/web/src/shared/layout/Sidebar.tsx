import Link from 'next/link';
import { currentUser } from './currentUser';
import { NavigationLinks } from './NavigationLinks';

export function Sidebar() {
  return (
    <aside className="sidebar">
      <div className="brand">InterWallets</div>
      <nav className="sidebar-nav" aria-label="Navegación principal">
        <NavigationLinks variant="sidebar" />
      </nav>
      <div className="side-foot">
        <Link className="button button-primary sidebar-transfer" href="/transferir">
          Transferir ⇄
        </Link>
        <div className="me">
          <span className="me-avatar" aria-hidden="true">{currentUser.initials}</span>
          <div className="me-info">
            <strong className="me-name">{currentUser.name}</strong>
            <span className="me-role">{currentUser.role}</span>
          </div>
        </div>
      </div>
    </aside>
  );
}
