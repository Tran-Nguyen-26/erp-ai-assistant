import { GROUPS } from './app';
import { routes } from './app.routes';

describe('app routes', () => {
  it('every sidebar menu item has a registered route', () => {
    const children = routes.find((r) => r.path === '')?.children ?? [];
    const paths = new Set(children.map((r) => '/' + r.path));
    const missing = GROUPS.flatMap((g) => g.items.map((i) => i.path)).filter((p) => !paths.has(p));
    expect(missing).toEqual([]);
  });

  it('detail screens used by navigation are registered', () => {
    const children = routes.find((r) => r.path === '')?.children ?? [];
    for (const p of ['entry/:id', 'review/:id', 'approval/:id']) {
      expect(children.some((r) => r.path === p))
        .withContext(p)
        .toBeTrue();
    }
  });
});
