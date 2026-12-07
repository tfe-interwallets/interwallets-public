export interface NavItem {
  label: string;
  path: string;
  icon: string;
}

export const navigationItems: readonly NavItem[] = [
  { label: 'Inicio', path: '/inicio', icon: '⌂' },
  { label: 'Cuentas', path: '/cuentas', icon: '▤' },
  { label: 'Movimientos', path: '/movimientos', icon: '↕' },
  { label: 'Transferir', path: '/transferir', icon: '⇄' },
  { label: 'Proveedores', path: '/proveedores', icon: '⛓' },
  { label: 'Mi cuenta', path: '/mi-cuenta', icon: '◉' },
  { label: 'Más', path: '/mas', icon: '⋯' },
] as const;
