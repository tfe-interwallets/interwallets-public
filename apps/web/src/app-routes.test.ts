import { readdirSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';

function collectRoutes(dir: string, base = ''): string[] {
  const routes: string[] = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    if (entry.isDirectory()) {
      routes.push(...collectRoutes(join(dir, entry.name), `${base}/${entry.name}`));
    } else if (entry.name === 'page.tsx') {
      routes.push(base.replace(/\/\([^)]*\)/g, '').replace(/\/+/g, '/') || '/');
    }
  }
  return routes;
}

const routes = collectRoutes(join(process.cwd(), 'app'));

describe('App Router file routes', () => {
  it('declares one page per designed screen plus the root redirect', () => {
    expect(routes).toHaveLength(47);
  });

  it('includes every main section and the evaluation console', () => {
    expect(routes).toEqual(
      expect.arrayContaining([
        '/',
        '/inicio',
        '/cuentas',
        '/cuentas/[id]',
        '/movimientos',
        '/transferir',
        '/proveedores',
        '/mas',
        '/mi-cuenta',
        '/login',
        '/error/404',
        '/consola/metricas',
      ]),
    );
  });

  it('has no duplicated route paths', () => {
    expect(new Set(routes).size).toBe(routes.length);
  });
});
