import { expect, test } from '@playwright/test';
import { mockApi } from './mock-api';

// Loading, empty and error states with Zé (mockup "Carregando" and "Sem resultado"), desktop and mobile.

test('a new search shows Zé thinking and a skeleton until the results arrive', async ({ page }) => {
  const api = await mockApi(page);
  api.searchDelay = 1500;
  await page.goto('/?text=draw%20a%20card');

  const status = page.getByRole('status').filter({ hasText: 'O Zé está procurando…' });
  await expect(status).toContainText('Cartas com “draw a card” no texto');
  await expect(page.getByRole('region', { name: 'Resultados' })).toHaveAttribute(
    'aria-busy',
    'true',
  );

  await expect(page.getByText('O Zé achou 81 cartas')).toBeVisible();
  await expect(status).toBeHidden();
});

test('nothing found: Zé says so and takes the words to the Oracle text', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/?q=xyzzy%20drag%C3%A3o&colors=U');

  const empty = page.getByRole('status').filter({ hasText: 'Ops, o Zé não achou nada' });
  await expect(empty.getByRole('heading', { name: 'Ops, o Zé não achou nada' })).toBeVisible();
  await expect(empty).toContainText('Nenhuma carta com o nome “xyzzy dragão”.');
  await expect(empty.getByRole('button', { name: 'Limpar filtros' })).toBeVisible();

  await empty.getByRole('button', { name: 'Buscar no texto Oracle' }).click();
  await expect(page).toHaveURL(/[?&]text=xyzzy/);
  expect(api.searches.at(-1)?.get('text')).toBe('xyzzy dragão');
  await expect(
    page.getByRole('combobox', { name: 'Buscar no texto Oracle das cartas' }),
  ).toHaveValue('xyzzy dragão');
  await expect(page.getByText('Nenhuma carta com “xyzzy dragão” no texto.')).toBeVisible();

  await page.getByRole('button', { name: 'Limpar filtros' }).click();
  await expect(page).not.toHaveURL(/colors=/);
});

test('a server error: Zé "ops" and "Tentar de novo"', async ({ page }) => {
  const api = await mockApi(page);
  api.failSearches = true;
  await page.goto('/?q=lightning');

  const alert = page.getByRole('alert');
  await expect(alert).toContainText('Ops, algo deu errado na busca');

  api.failSearches = false;
  await alert.getByRole('button', { name: 'Tentar de novo' }).click();
  await expect(page.getByText('O Zé achou 81 cartas')).toBeVisible();
});

test('an unknown page: Zé "ops" and a way to search', async ({ page }) => {
  await page.goto('/nao-existe');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Ops, essa página não existe');
  await page.getByRole('link', { name: 'Buscar cartas' }).click();
  await expect(page).toHaveURL('/');
});
