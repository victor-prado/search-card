import { expect, test } from '@playwright/test';
import { mockApi } from './mock-api';

// The "Sobre" page: reached from the header (desktop) or the footer (phone), back to the search.

test('opens "Sobre" from the search and goes back to the same results', async ({ page }, info) => {
  await mockApi(page);
  await page.goto('/?q=lightning');
  await expect(page.getByText(/^O Zé achou/)).toBeVisible();

  if (info.project.name === 'mobile') {
    // Phones: no "Sobre" in the header, it is the footer's "Sobre o projeto"
    await expect(page.getByRole('banner').getByRole('link', { name: 'Sobre' })).toHaveCount(0);
    await page.getByRole('contentinfo').getByRole('link', { name: 'Sobre o projeto' }).click();
  } else {
    await page.getByRole('banner').getByRole('link', { name: 'Sobre' }).click();
  }

  await expect(page).toHaveURL('/sobre');
  await expect(page).toHaveTitle(/^Sobre · /);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Sobre o Mana Bem');
  for (const section of [
    'O que dá pra fazer',
    'Quem é o Zé Maninha?',
    'Estamos em beta',
    'De onde vêm os dados',
    'Quem faz',
    'Agradecimentos',
  ]) {
    await expect(page.getByRole('heading', { level: 2, name: section })).toBeVisible();
  }
  await expect(page.getByText('Feito por Victor Prado')).toBeVisible();
  await expect(page.getByText(/Política de Conteúdo de Fãs/)).toBeVisible();
  // The attribution stays in the footer; on the page itself, no link to itself
  await expect(page.getByRole('contentinfo').getByRole('link', { name: 'Scryfall' })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Sobre o projeto' })).toHaveCount(0);
  if (info.project.name !== 'mobile') {
    await expect(page.getByRole('banner').getByRole('link', { name: 'Sobre' })).toHaveAttribute(
      'aria-current',
      'page',
    );
  }

  await page.getByRole('link', { name: 'Voltar para a busca' }).click();
  await expect(page).toHaveURL('/?q=lightning');
  await expect(page).not.toHaveTitle(/^Sobre/);
  await expect(page.getByText(/^O Zé achou/)).toBeVisible();
});

test('opened by a direct link, "Voltar para a busca" goes to a fresh search', async ({ page }) => {
  await mockApi(page);
  await page.goto('/sobre');
  await page.getByRole('link', { name: 'Voltar para a busca' }).click();
  await expect(page).toHaveURL('/');
});

test('the thanks section explains how to get a name in it while it is empty', async ({ page }) => {
  await mockApi(page);
  await page.goto('/sobre');
  const thanks = page.getByRole('region', { name: 'Agradecimentos' });
  await expect(thanks).toContainText('Quem deixar o nome junto com o feedback aparece aqui');
  await expect(thanks.getByRole('listitem')).toHaveCount(0);
});
