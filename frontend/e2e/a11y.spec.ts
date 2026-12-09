import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';
import { CARDS, DECKS, SYMBOLS_CARD, mockApi } from './mock-api';

// Accessibility audit (axe-core, WCAG 2.1 A/AA) of every screen of the mockup, desktop and mobile.
// Serious and critical violations fail the test; the report lists each rule and the offending nodes.

async function audit(page: Page, disabledRules: string[] = []) {
  const { violations } = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'])
    .disableRules(disabledRules)
    .analyze();
  const blocking = violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  const report = blocking.map(
    (v) =>
      `${v.id} (${v.impact}): ${v.help}\n  ${v.nodes.map((n) => n.target.join(' ')).join('\n  ')}`,
  );
  expect(report, report.join('\n')).toEqual([]);
}

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test('search: welcome and results', async ({ page }) => {
  await page.goto('/?q=lightning&colors=R');
  await expect(page.getByText(/^\d+ cartas? encontradas?$/)).toBeVisible();
  await audit(page);
});

test('search: autocomplete', async ({ page }) => {
  await page.goto('/');
  await page
    .getByRole('combobox', { name: 'Buscar pelo nome da carta' })
    .pressSequentially('lightning b', { delay: 30 });
  await expect(page.getByRole('listbox', { name: 'Sugestões' })).toBeVisible();
  await audit(page);
});

test('search: nothing found', async ({ page }) => {
  await page.goto('/?q=xyzzy&colors=U');
  await expect(page.getByText('Nenhuma carta encontrada')).toBeVisible();
  await audit(page);
});

test('search: loading', async ({ page }) => {
  await page.route(
    (url) => url.pathname === '/api/cards/search',
    () => new Promise(() => {}), // never answers
  );
  await page.goto('/?text=draw%20a%20card');
  await expect(page.getByText('Procurando…')).toBeVisible();
  await audit(page);
});

test('search: filter sheet (mobile)', async ({ page }, info) => {
  test.skip(info.project.name !== 'mobile', 'the filter sheet is mobile only');
  await page.goto('/?q=lightning');
  await expect(page.getByText(/^\d+ cartas? encontradas?$/)).toBeVisible();
  await page.getByRole('button', { name: /^Filtros/ }).click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await page.waitForTimeout(400); // the dialog's entry transition
  await audit(page);
});

test('feedback dialog: the form and the thanks', async ({ page }) => {
  await page.goto('/sobre');
  await page.getByRole('main').getByRole('button', { name: 'Opine' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Conta pra gente' })).toBeVisible();
  await page.waitForTimeout(400); // the dialog's entry transition
  await audit(page);

  await dialog.getByLabel('Diga o que quiser').fill('oi');
  await dialog.getByRole('button', { name: 'Enviar' }).click();
  await expect(dialog.getByRole('button', { name: 'Voltar ao Mana Bem' })).toBeVisible();
  await audit(page);
});

test('about page', async ({ page }) => {
  const api = await mockApi(page);
  api.thanks = ['Ana', 'Bruno'];
  await page.goto('/sobre');
  await expect(
    page.getByRole('region', { name: 'Agradecimentos' }).getByRole('listitem'),
  ).toHaveCount(2);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Sobre o Mana Bem');
  await expect(page.getByRole('img', { name: 'Victor Prado' })).toBeVisible();
  await audit(page);
});

for (const [name, card] of [
  ['double-faced', CARDS.delver],
  ['single-faced', CARDS.bolt],
  ['split', CARDS.fireIce],
  ['mana symbols in the text', SYMBOLS_CARD],
] as const) {
  test(`detail: ${name} card`, async ({ page }) => {
    await page.goto(`/cards/${card.id}`);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expect(page.getByRole('region', { name: 'Preço estimado' })).toBeVisible();
    await audit(page);
  });
}

test('detail: in Windows high contrast, the format pills keep their icons', async ({ page }) => {
  await page.emulateMedia({ forcedColors: 'active' });
  await page.goto(`/cards/${CARDS.bolt.id}`);
  const pills = page.getByRole('region', { name: 'Formatos' }).getByRole('listitem');
  await expect(pills.first().locator('svg')).toBeVisible();
  await expect(pills.nth(7)).toHaveCSS('border-top-style', 'dashed');
  // Contrast is the system palette's job in this mode, not the page's
  await audit(page, ['color-contrast']);
});

test('detail: in Windows high contrast, the symbols in the text stay visible', async ({ page }) => {
  await page.emulateMedia({ forcedColors: 'active' });
  await page.goto(`/cards/${SYMBOLS_CARD.id}`);
  const tap = page.locator('.face__text').getByRole('img', { name: 'virar' });
  await expect(tap).toBeVisible();
  // The glyph is drawn in the system's text color, not hidden with the pip's background
  const color = await tap.evaluate((el) => getComputedStyle(el).color);
  const background = await page
    .locator('.face')
    .first()
    .evaluate((el) => getComputedStyle(el).backgroundColor);
  expect(color).not.toBe(background);
  await audit(page, ['color-contrast']);
});

test('detail: the tournament decks of a card (proposta 016)', async ({ page }) => {
  await page.goto(`/cards/${CARDS.bolt.id}`);
  await expect(page.getByRole('region', { name: 'Em torneios' })).toBeVisible();
  await audit(page);
});

test('tournament deck, opened from a card (with the preview on the desktop)', async ({ page }) => {
  await page.goto(`/decks/${DECKS.league.id}?carta=${CARDS.bolt.id}`);
  await expect(page.getByRole('region', { name: 'Preço estimado do deck' })).toBeVisible();
  await audit(page);
});

test('detail: a commander in cEDH (proposta 017)', async ({ page }) => {
  await page.goto(`/cards/${CARDS.kinnan.id}`);
  await expect(page.getByRole('region', { name: 'Em torneios' })).toBeVisible();
  await audit(page);
});

test('cEDH deck, with its commander', async ({ page }) => {
  await page.goto(`/decks/${DECKS.cedh.id}?carta=${CARDS.kinnan.id}`);
  await expect(page.getByRole('region', { name: 'Comandante' })).toBeVisible();
  await audit(page);
});

test('cEDH deck in Windows high contrast', async ({ page }) => {
  await page.emulateMedia({ forcedColors: 'active' });
  await page.goto(`/decks/${DECKS.cedh.id}?carta=${CARDS.kinnan.id}`);
  await expect(page.getByRole('region', { name: 'Comandante' })).toBeVisible();
  // Colors are the system's in this mode: the contrast rule is not the page's to meet
  await audit(page, ['color-contrast']);
});

test('tournament deck: unknown', async ({ page }) => {
  await page.goto('/decks/123456789');
  await expect(page.getByRole('heading', { name: 'Deck não encontrado' })).toBeVisible();
  await audit(page);
});

test('detail: every ruling open', async ({ page }) => {
  await page.goto(`/cards/${CARDS.delver.id}`);
  await page.getByRole('button', { name: 'Ver mais 2 notas' }).click();
  await expect(page.getByRole('button', { name: 'Ver menos' })).toBeVisible();
  await audit(page);
});

test('detail: suggestions in the header field', async ({ page }) => {
  await page.goto(`/cards/${CARDS.bolt.id}`);
  await page
    .getByRole('combobox', { name: 'Buscar outra carta' })
    .pressSequentially('lightning b', { delay: 30 });
  await expect(page.getByRole('listbox', { name: 'Sugestões' })).toBeVisible();
  await audit(page);
});

test('detail: "Busca avançada" open (panel on the desktop, sheet on phones)', async ({
  page,
}, info) => {
  await page.goto('/?q=lightning&colors=R&format=commander');
  if (info.project.name === 'mobile') {
    await page
      .getByRole('link', { name: /^Lightning Bolt/ })
      .first()
      .click();
  } else {
    await page.getByRole('row', { name: /^Lightning Bolt/ }).click();
  }
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
  await page.getByRole('button', { name: 'Busca avançada' }).click();
  if (info.project.name === 'mobile') {
    await expect(
      page.getByRole('dialog').getByRole('heading', { name: 'Busca avançada' }),
    ).toBeVisible();
  } else {
    await expect(page.getByRole('region', { name: 'Busca avançada' })).toBeVisible();
  }
  await audit(page);
});

test('detail: the "Impressão" list open (menu on the desktop, sheet on phones)', async ({
  page,
}) => {
  await page.goto(`/cards/${CARDS.delver.id}`);
  await page.getByRole('button', { name: /^Impressão · 8 no total/ }).click();
  await expect(page.getByRole('listbox', { name: 'Impressões' }).getByRole('option')).toHaveCount(
    8,
  );
  // The menu fades in: half transparent, its colors would fail the contrast check
  await expect(page.locator('.q-menu, .q-dialog__inner').first()).not.toHaveClass(/q-transition/);
  await audit(page);
});

test('detail: the "Impressão" list in Windows high contrast', async ({ page }) => {
  await page.emulateMedia({ forcedColors: 'active' });
  await page.goto(`/cards/${CARDS.delver.id}?impressao=mid-47`);
  await page.getByRole('button', { name: /^Impressão · 8 no total/ }).click();
  await expect(page.getByRole('option', { selected: true })).toContainText('Midnight Hunt');
  // Colors are the system's in this mode: the contrast rule is not the page's to meet
  await audit(page, ['color-contrast']);
});

test('detail: in Portuguese', async ({ page }) => {
  await page.goto(`/cards/${CARDS.delver.id}?lang=pt`);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(/^Investigador de Segredos/);
  await audit(page);
});

test('detail: never printed in Portuguese', async ({ page }) => {
  await page.goto(`/cards/${CARDS.akki.id}`);
  await expect(page.getByText(/não foi impressa em português/)).toBeVisible();
  await audit(page);
});

test('detail: unknown card, and an unknown page', async ({ page }) => {
  await page.goto('/cards/does-not-exist');
  await expect(page.getByRole('alert')).toBeVisible();
  await audit(page);
  await page.goto('/nao-existe');
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await audit(page);
});
