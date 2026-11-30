import { expect, test, type Page } from '@playwright/test';
import { CARDS, PRINTINGS, mockApi } from './mock-api';

// The "Impressão" combobox of the detail (proposal 015): every paper printing of the card, a menu under
// it on desktops and a bottom sheet on phones; choosing one swaps the image, the credit and the price.

const mid = PRINTINGS.delver.find((p) => p.setCode === 'mid')!;
const representative = PRINTINGS.delver.find((p) => p.representative)!;

/** The closed combobox: its name is the label plus what it shows now. */
const trigger = (page: Page) => page.getByRole('button', { name: /^Impressão · \d+ no total/ });

async function open(page: Page) {
  await trigger(page).click();
  const list = page.getByRole('listbox', { name: 'Impressões' });
  await expect(list).toBeVisible();
  return list;
}

test('starts on the representative printing and loads the list only when opened', async ({
  page,
}) => {
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.delver.id}`);

  await expect(trigger(page)).toHaveAccessibleName(
    /^Impressão · 8 no total Innistrad Remastered INR · 2025 · R\$\s1,66$/,
  );
  await expect(trigger(page)).toHaveAttribute('aria-expanded', 'false');
  // The credit no longer names the set: the combobox does
  await expect(page.getByText(/Impressão representativa:/)).toHaveCount(0);
  expect(api.printingRequests).toBe(0);

  const list = await open(page);
  expect(api.printingRequests).toBe(1);
  await expect(trigger(page)).toHaveAttribute('aria-expanded', 'true');
  const options = list.getByRole('option');
  await expect(options).toHaveCount(8);
  // Newest first; the representative one checked and tagged; the Portuguese ones tagged
  await expect(options.first()).toContainText('Secret Lair Drop');
  const checked = list.getByRole('option', { selected: true });
  await expect(checked).toHaveCount(1);
  await expect(checked).toContainText('Innistrad Remastered');
  await expect(checked).toContainText('representativa');
  await expect(list.getByRole('option', { name: /Innistrad: Midnight Hunt/ })).toContainText(
    'em português',
  );
});

test('choosing a printing swaps the image of each face, the credit and the price, and goes in the URL', async ({
  page,
}) => {
  await mockApi(page);
  await page.goto(`/cards/${CARDS.delver.id}`);
  const list = await open(page);
  await list.getByRole('option', { name: /Innistrad: Midnight Hunt/ }).click();

  await expect(list).toBeHidden();
  await expect(page).toHaveURL(/[?&]impressao=mid-47(&|$)/);
  await expect(trigger(page)).toHaveAccessibleName(
    /Innistrad: Midnight Hunt MID · 2021 · R\$\s1,41$/,
  );
  const image = page.locator('img.detail__image');
  await expect(image).toHaveAttribute('src', mid.faces[0]!.imageUrl);
  await expect(page.getByText(`Ilustração: ${mid.faces[0]!.artist}`)).toBeVisible();
  await page.getByRole('button', { name: 'Ver verso' }).click();
  await expect(image).toHaveAttribute('src', mid.faces[1]!.imageUrl);

  const price = page.getByRole('region', { name: 'Preço estimado' });
  await expect(price).toContainText(/≈\sR\$\s1,41/);
  await expect(price).toContainText('impressão de Innistrad: Midnight Hunt (MID)');
  // The text is the card's, whatever the printing
  await expect(page.getByRole('article', { name: 'Frente: Delver of Secrets' })).toBeVisible();

  // A link opens on that printing; the representative one takes the parameter out
  await page.reload();
  await expect(image).toHaveAttribute('src', mid.faces[0]!.imageUrl);
  const again = await open(page);
  await expect(again.getByRole('option', { selected: true })).toContainText('Midnight Hunt');
  await again
    .getByRole('option', { name: new RegExp(representative.setName) })
    .first()
    .click();
  await expect(page).not.toHaveURL(/impressao=/);
  await expect(image).toHaveAttribute('src', CARDS.delver.faces[0]!.imageUrl);
});

test('the list filters by set or year, sorts by price and keeps the Portuguese ones', async ({
  page,
}, info) => {
  await mockApi(page);
  await page.goto(`/cards/${CARDS.bolt.id}`);
  const list = await open(page);
  await expect(list.getByRole('option')).toHaveCount(70);

  // Every word: the set name or code, the year (Magic 2011 came out in 2010)
  await page.getByPlaceholder('Filtrar por edição ou ano…').fill('magic 2010');
  await expect(list.getByRole('option')).toHaveCount(3);
  await page.getByPlaceholder('Filtrar por edição ou ano…').fill('M10');
  await expect(list.getByRole('option')).toHaveCount(1);
  await expect(list.getByRole('option')).toContainText('Magic 2010');
  await page.getByPlaceholder('Filtrar por edição ou ano…').fill('');

  await page.getByRole('button', { name: 'Mais baratas' }).click();
  await expect(list.getByRole('option').first()).toContainText(/R\$\s3,12/);

  if (info.project.name === 'mobile') {
    await page.getByLabel('Só as que saíram em português').check();
  } else {
    await page.getByRole('button', { name: 'Em português' }).click();
  }
  await expect(list.getByRole('option')).toHaveCount(7);
});

test('the keyboard: Enter opens it, the arrows move, Enter chooses and Esc closes', async ({
  page,
}, info) => {
  test.skip(info.project.name === 'mobile', 'the sheet of phones is for touch');
  await mockApi(page);
  await page.goto(`/cards/${CARDS.delver.id}`);
  await trigger(page).focus();
  await page.keyboard.press('Enter');
  const filter = page.getByRole('combobox', { name: 'Filtrar impressões' });
  await expect(filter).toBeFocused();
  // From the representative one (the second), two down: the fourth, the 2023 Secret Lair
  await page.keyboard.press('ArrowDown');
  await page.keyboard.press('ArrowDown');
  const active = await filter.getAttribute('aria-activedescendant');
  await expect(page.locator(`[id="${active}"]`)).toContainText('SLD · 2023');
  await page.keyboard.press('Enter');
  await expect(page).toHaveURL(/impressao=sld-722/);
  await expect(trigger(page)).toBeFocused();
  // No price for this one: the price says so
  await expect(page.getByRole('region', { name: 'Preço estimado' })).toContainText(
    /impressão de Secret Lair Drop \(SLD\)/i,
  );

  await page.keyboard.press('Enter');
  await expect(filter).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('listbox', { name: 'Impressões' })).toBeHidden();
});

test('in Portuguese the text stays translated, and a chosen printing brings its own image', async ({
  page,
}) => {
  await mockApi(page);
  await page.goto(`/cards/${CARDS.bolt.id}?lang=pt`);
  const raio = CARDS.bolt.translations.pt;
  await expect(page.locator('img.detail__image')).toHaveAttribute('src', raio.imageUrl);
  // Without a choice, the combobox says which printing the Portuguese image is
  await expect(trigger(page)).toHaveAccessibleName(/Impressão em português CLB · 2022$/);

  const list = await open(page);
  await list.getByRole('option', { name: /Magic 2010/ }).click();
  const m10 = PRINTINGS.bolt.find((p) => p.setCode === 'm10')!;
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Raio');
  await expect(page.locator('img.detail__image')).toHaveAttribute('src', m10.imageUrl);
  await expect(page).toHaveURL(/lang=pt/);
  await expect(page).toHaveURL(/impressao=m10-146/);
});

test('a card without paper printings has no combobox, and the credit names the set', async ({
  page,
}) => {
  await mockApi(page);
  await page.route('**/api/cards/' + CARDS.akki.id, (route) =>
    route.fulfill({
      json: { ...CARDS.akki, printingsCount: 0 },
      headers: { 'Access-Control-Allow-Origin': '*' },
    }),
  );
  await page.goto(`/cards/${CARDS.akki.id}`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await expect(trigger(page)).toHaveCount(0);
  await expect(page.getByText(/CHK/)).toBeVisible();
});

test('a list that fails to load says so and tries again', async ({ page }) => {
  const api = await mockApi(page);
  api.failPrintings = true;
  await page.goto(`/cards/${CARDS.delver.id}`);
  await trigger(page).click();
  await expect(page.getByRole('alert')).toContainText('Não foi possível carregar as impressões.');
  api.failPrintings = false;
  await page.getByRole('button', { name: 'Tentar de novo' }).click();
  await expect(page.getByRole('listbox', { name: 'Impressões' }).getByRole('option')).toHaveCount(
    8,
  );
});

test('opening and choosing are events, with the position, the order and the Portuguese filter', async ({
  page,
}) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.delver.id}`);
  const list = await open(page);
  await page.getByRole('button', { name: 'Mais baratas' }).click();
  await list.getByRole('option').nth(2).click();
  await expect(page).toHaveURL(/impressao=/);

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []))
    .toEqual(
      expect.arrayContaining([
        expect.objectContaining({ name: 'printings_open' }),
        expect.objectContaining({
          name: 'printing_select',
          props: { position: '2-5', sort: 'cheapest', pt_only: 'false' },
        }),
      ]),
    );
});
