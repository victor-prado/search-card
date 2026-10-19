import { expect, test } from '@playwright/test';
import { mockApi } from './mock-api';

// Loading, empty and error states with the symbol (mockup "Carregando" and "Sem resultado"), desktop and mobile.

test('a new search shows the drop with the spinning arc and a skeleton until the results arrive', async ({
  page,
}) => {
  const api = await mockApi(page);
  api.searchDelay = 2500;
  await page.goto('/?text=draw%20a%20card');

  const status = page.getByRole('status').filter({ hasText: 'Procurando…' });
  await expect(status).toContainText('Cartas com “draw a card” no texto');
  await expect(status.locator('.search-loading__spin')).toHaveCSS('animation-name', /^arc-spin/);
  await expect(page.getByRole('region', { name: 'Resultados' })).toHaveAttribute(
    'aria-busy',
    'true',
  );

  await expect(page.getByText('81 cartas encontradas')).toBeVisible();
  await expect(status).toBeHidden();
});

test('the loading arc stands still with prefers-reduced-motion', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  const api = await mockApi(page);
  api.searchDelay = 1500;
  await page.goto('/?text=draw%20a%20card');

  const status = page.getByRole('status').filter({ hasText: 'Procurando…' });
  await expect(status.locator('.search-loading__spin')).toHaveCSS('animation-name', 'none');
});

test('nothing found: says so and takes the words to the card text', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/?q=xyzzy%20drag%C3%A3o&colors=U');

  const empty = page.getByRole('status').filter({ hasText: 'Nenhuma carta encontrada' });
  await expect(empty.getByRole('heading', { name: 'Nenhuma carta encontrada' })).toBeVisible();
  await expect(empty).toContainText('Nenhuma carta com o nome “xyzzy dragão”.');
  await expect(empty.getByRole('button', { name: 'Limpar filtros' })).toBeVisible();

  await empty.getByRole('button', { name: 'Buscar no texto da carta' }).click();
  await expect(page).toHaveURL(/[?&]text=xyzzy/);
  expect(api.searches.at(-1)?.get('text')).toBe('xyzzy dragão');
  await expect(page.getByRole('combobox', { name: 'Buscar no texto da carta' })).toHaveValue(
    'xyzzy dragão',
  );
  await expect(page.getByText('Nenhuma carta com “xyzzy dragão” no texto.')).toBeVisible();

  await page.getByRole('button', { name: 'Limpar filtros' }).click();
  await expect(page).not.toHaveURL(/colors=/);
});

test('a server error: a message and "Tentar de novo"', async ({ page }) => {
  const api = await mockApi(page);
  api.failSearches = true;
  await page.goto('/?q=lightning');

  const alert = page.getByRole('alert');
  await expect(alert).toContainText('Algo deu errado na busca');

  api.failSearches = false;
  await alert.getByRole('button', { name: 'Tentar de novo' }).click();
  await expect(page.getByText('81 cartas encontradas')).toBeVisible();
});

test('an unknown page: a message and a way to search', async ({ page }) => {
  await page.goto('/nao-existe');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Essa página não existe');
  await page.getByRole('link', { name: 'Buscar cartas' }).click();
  await expect(page).toHaveURL('/');
});
