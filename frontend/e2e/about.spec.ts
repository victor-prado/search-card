import { expect, test } from '@playwright/test';
import { mockApi } from './mock-api';

// The "Sobre" page: reached from the header (desktop) or the footer (phone), back to the search.

test('opens "Sobre" from the search and goes back to the same results', async ({ page }, info) => {
  await mockApi(page);
  await page.goto('/?q=lightning');
  await expect(page.getByText(/^\d+ cartas? encontradas?$/)).toBeVisible();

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
    'Por que uma gota com um certo?',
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
  await expect(page.getByText(/^\d+ cartas? encontradas?$/)).toBeVisible();
});

test('opened by a direct link, "Voltar para a busca" goes to a fresh search', async ({ page }) => {
  await mockApi(page);
  await page.goto('/sobre');
  await page.getByRole('link', { name: 'Voltar para a busca' }).click();
  await expect(page).toHaveURL('/');
});

test('the thanks list shows the approved names', async ({ page }) => {
  const api = await mockApi(page);
  api.thanks = ['Ana', 'Bruno', 'Carla Souza'];
  await page.goto('/sobre');
  const thanks = page.getByRole('region', { name: 'Agradecimentos' });
  await expect(thanks.getByRole('listitem')).toHaveText(['Ana', 'Bruno', 'Carla Souza']);
  await expect(thanks).toContainText('Valeu a todo mundo que ajudou o Mana Bem no beta');
  await expect(thanks).toContainText(
    'Quer tirar seu nome daqui? Mande um recado pelo Opine pedindo.',
  );
});

test('nobody to thank yet: the section explains how to get a name in it', async ({ page }) => {
  await mockApi(page);
  await page.goto('/sobre');
  const thanks = page.getByRole('region', { name: 'Agradecimentos' });
  await expect(thanks).toContainText('Quem deixar o nome junto com o feedback pode aparecer aqui');
  await expect(thanks.getByRole('listitem')).toHaveCount(0);
});

test('the thanks API failing leaves the rest of the page alone', async ({ page }) => {
  const api = await mockApi(page);
  api.thanks = null;
  await page.goto('/sobre');
  const thanks = page.getByRole('region', { name: 'Agradecimentos' });
  await expect(thanks).toContainText('Quem deixar o nome junto com o feedback pode aparecer aqui');
  await expect(page.getByText('Feito por Victor Prado')).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
});
