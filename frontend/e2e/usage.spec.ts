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
