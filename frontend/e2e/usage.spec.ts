import { expect, test } from '@playwright/test';
import { CARDS, mockApi } from './mock-api';

// Usage metrics (proposals 003 and 008): what the browser reports, and that it never identifies anyone.

test('reports the visit once a day, with yes/no answers only', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/');
  await expect.poll(() => api.usage.length).toBe(1);
  expect(api.usage[0]!.visit).toEqual({
    firstThisWeek: true,
    visitedLastWeek: false,
    firstEver: true,
  });

  await page.reload();
  await page.goto(`/cards/${CARDS.bolt.id}`);
  await page.waitForTimeout(500);
  expect(api.usage.filter((report) => report.visit)).toHaveLength(1);
});

test('switching the detail to Portuguese is an event, sent in the next batch', async ({ page }) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.bolt.id}`);
  await page
    .getByRole('group', { name: 'Idioma do texto' })
    .getByRole('button', { name: 'Português' })
    .click();
  await expect(page).toHaveURL(/[?&]lang=pt/);

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []).map((e) => e.name))
    .toContain('detail_lang_pt');
});

test('"Ver mais" in the rulings is an event, only when opening', async ({ page }) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.delver.id}`);

  await page.getByRole('button', { name: 'Ver mais 2 notas' }).click();
  await page.getByRole('button', { name: 'Ver menos' }).click();

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []).map((e) => e.name))
    .toContain('rulings_more');
  const sent = api.usage
    .flatMap((report) => report.events ?? [])
    .filter((e) => e.name === 'rulings_more');
  expect(sent).toHaveLength(1);
});

test('the LigaMagic link opens the card there in a new tab, and is an event', async ({
  page,
  context,
}) => {
  await page.clock.install();
  const api = await mockApi(page);
  // Never reach the real site from a test
  await context.route('https://www.ligamagic.com.br/**', (route) =>
    route.fulfill({ contentType: 'text/html', body: '<title>LigaMagic</title>' }),
  );
  await page.goto(`/cards/${CARDS.delver.id}`);

  const link = page.getByRole('link', { name: /Ver na LigaMagic/ });
  await expect(link).toHaveAttribute(
    'href',
    'https://www.ligamagic.com.br/?view=cards%2Fcard&card=Delver+of+Secrets',
  );
  await expect(link).toHaveAttribute('target', '_blank');
  const popup = context.waitForEvent('page');
  await link.click();
  await expect((await popup).url()).toContain('ligamagic.com.br');

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []).map((e) => e.name))
    .toContain('price_link');
});

test('a search typed and opened at the first result: how it started, how it ended', async ({
  page,
}) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto('/');
  const field = page.getByRole('combobox', { name: 'Buscar pelo nome da carta' });
  await field.fill('lightning');
  await field.press('Enter');
  await expect(page.getByText('81 cartas')).toBeVisible();

  await page.locator('a[href^="/cards/"]').first().click();
  await expect(page).toHaveURL(/\/cards\//);
  await page.clock.runFor(31_000);

  const events = () => api.usage.flatMap((report) => report.events ?? []);
  await expect.poll(events).toContainEqual({ name: 'search_entry', props: { via: 'enter' } });
  expect(events()).toContainEqual({
    name: 'search_outcome',
    props: { outcome: 'clicked', position: '1', mode: 'name' },
  });
  expect(events().some((e) => e.name === 'search_time')).toBe(true);
  // The visit carries the device, and nothing else about the browser
  expect(api.usage[0]!.events).toEqual([
    { name: 'client', props: { device: expect.any(String), display: 'browser' } },
  ]);
});
