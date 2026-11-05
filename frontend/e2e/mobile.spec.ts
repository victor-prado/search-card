import { expect, test } from '@playwright/test';
import { CARDS, mockApi } from './mock-api';

// Search screen, mobile layout: card list, bottom bar, filters in a sheet that apply on "Ver N resultados".

test('filters in the sheet only apply on "Ver N resultados"', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/?q=lightning');
  await expect(
    page.getByRole('list', { name: 'Cartas encontradas' }).getByRole('listitem'),
  ).toHaveCount(20);

  await page.getByRole('button', { name: /^Filtros/ }).click();
  const sheet = page.getByRole('dialog');
  await sheet.getByRole('button', { name: 'Vermelho' }).click();

  // Live count of the draft, without touching the URL yet
  await expect(sheet.getByRole('button', { name: 'Ver 18 resultados' })).toBeVisible();
  await expect(page).not.toHaveURL(/colors=/);

  await sheet.getByRole('button', { name: 'Ver 18 resultados' }).click();

  await expect(sheet).toBeHidden();
  await expect(page).toHaveURL(/[?&]colors=R/);
  await expect(page.getByText('18 cartas')).toBeVisible();
  expect(api.searches.at(-1)?.getAll('colors')).toEqual(['R']);
});

test('the sheet lists the most popular formats in Brazil first', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning');

  await page.getByRole('button', { name: /^Filtros/ }).click();
  await expect(
    page
      .getByRole('dialog')
      .getByRole('combobox', { name: 'Legal no formato' })
      .getByRole('option'),
  ).toHaveText([
    'Qualquer formato',
    'Commander',
    'Pauper',
    'Standard',
    'Modern',
    'Pioneer',
    'Legacy',
    'Vintage',
    'Historic',
    'Timeless',
    'Alchemy',
    'Brawl',
  ]);
});

test('opens a card from the list and comes back with "Voltar aos resultados"', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning');

  // The official Portuguese name under the English one
  await expect(page.getByRole('link', { name: /^Lightning Bolt/ })).toContainText('Raio');
  await page.getByRole('link', { name: /^Lightning Bolt/ }).click();
  await expect(page).toHaveURL(`/cards/${CARDS.bolt.id}`);
  // The way back is at the top of the page, as on the desktop (proposal 012: the header has the
  // search field), and the attribution stays in the footer
  await expect(page.getByRole('contentinfo').getByRole('link', { name: 'Scryfall' })).toBeVisible();
  await page.getByRole('main').getByRole('link', { name: 'Voltar aos resultados' }).click();

  await expect(page).toHaveURL(/\?q=lightning/);
});

test('bottom bar flips the sort, and the sheet sorts on "Ver N resultados"', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/?text=damage');
  await expect(page.getByText(/^\d+ cartas? encontradas?$/)).toBeVisible();

  await page.getByRole('button', { name: 'Ordem crescente. Tocar para inverter' }).click();
  await expect(page).toHaveURL(/[?&]dir=desc/);
  expect(api.searches.at(-1)?.get('sort')).toBe('name');
  expect(api.searches.at(-1)?.get('dir')).toBe('desc');

  await page.getByRole('button', { name: /^Filtros/ }).click();
  const sheet = page.getByRole('dialog');
  await sheet.getByLabel('Ordenar por').selectOption({ label: 'Preço' });
  await expect(sheet.getByRole('button', { name: 'Ordem decrescente' })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
  await expect(page).not.toHaveURL(/sort=price/);

  await sheet.getByRole('button', { name: /^Ver (\d|resultados)/ }).click();
  await expect(page).toHaveURL(/[?&]sort=price/);
  await expect(page).not.toHaveURL(/dir=/);
  expect(api.searches.at(-1)?.get('dir')).toBe('desc');
});

test('home page: "Filtros avançados" open the filter sheet', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/');

  await expect(
    page.getByRole('heading', { level: 1, name: 'Pra você mandar bem no Magic' }),
  ).toBeVisible();
  // No bottom bar and no results before a search
  await expect(page.getByRole('button', { name: /^Filtros$/ })).toHaveCount(0);
  expect(api.searches).toHaveLength(0);

  await page.getByRole('button', { name: 'Filtros avançados' }).click();
  const sheet = page.getByRole('dialog');
  await sheet.getByRole('button', { name: 'Vermelho' }).click();
  await sheet.getByRole('button', { name: 'Ver 18 resultados' }).click();

  await expect(sheet).toBeHidden();
  await expect(page).toHaveURL(/\/\?colors=R$/);
  await expect(page.getByText('18 cartas')).toBeVisible();

  await page.goBack();
  await expect(page).toHaveURL('/');
});
