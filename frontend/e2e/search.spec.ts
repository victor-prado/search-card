import { expect, test } from '@playwright/test';
import { CARDS, mockApi } from './mock-api';

// Search screen, desktop layout (table + filter sidebar). Mobile: mobile.spec.ts.

test('autocomplete suggests while typing and opens the chosen card', async ({ page }) => {
  await mockApi(page);
  await page.goto('/');

  await page
    .getByRole('combobox', { name: 'Buscar pelo nome da carta' })
    .pressSequentially('lightning b', { delay: 30 });
  const suggestions = page.getByRole('listbox', { name: 'Sugestões' });
  await expect(suggestions.getByRole('option', { name: /^Lightning Bolt/ })).toBeVisible();
  await expect(suggestions.getByRole('option', { name: /^Lightning Bolt/ })).toContainText(
    'Instant',
  );

  await suggestions.getByRole('option', { name: /^Lightning Bolt/ }).click();

  await expect(page).toHaveURL(`/cards/${CARDS.bolt.id}`);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
});

test('autocomplete finds a card by its Portuguese name', async ({ page }) => {
  await mockApi(page);
  await page.goto('/');

  await page
    .getByRole('combobox', { name: 'Buscar pelo nome da carta' })
    .pressSequentially('rai', { delay: 30 });
  const suggestions = page.getByRole('listbox', { name: 'Sugestões' });
  // The name that matched on top, the English one and the type below
  const raio = suggestions.getByRole('option', { name: /^Raio/ });
  await expect(raio).toContainText('Lightning Bolt · Instant');
  await expect(raio.locator('strong')).toHaveText('Rai');

  await raio.click();
  await expect(page).toHaveURL(`/cards/${CARDS.bolt.id}`);
});

test('autocomplete shows the Portuguese name under an English match', async ({ page }) => {
  await mockApi(page);
  await page.goto('/');

  await page
    .getByRole('combobox', { name: 'Buscar pelo nome da carta' })
    .pressSequentially('lightning b', { delay: 30 });
  const suggestions = page.getByRole('listbox', { name: 'Sugestões' });
  await expect(suggestions.getByRole('option', { name: /^Lightning Bolt/ })).toContainText(
    'Raio · Instant',
  );
});

test('results show the Portuguese name under the English one', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning');

  await expect(page.getByRole('row', { name: /^Lightning Bolt/ })).toContainText('Raio');
  await expect(page.getByRole('row', { name: /^Lightning Axe/ })).toContainText(
    'Machado Relampejante',
  );
});

test('a search, its filters and its sort live in the URL', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/');

  await page.getByRole('combobox', { name: 'Buscar pelo nome da carta' }).fill('lightning');
  await page.getByRole('combobox', { name: 'Buscar pelo nome da carta' }).press('Enter');
  await expect(page).toHaveURL(/[?&]q=lightning/);
  await expect(page.getByText('81 cartas')).toBeVisible();
  await expect(page.getByRole('row', { name: /^Lightning Bolt/ })).toBeVisible();

  await page.getByRole('button', { name: 'Vermelho', exact: true }).click();
  await expect(page).toHaveURL(/[?&]colors=R/);
  await expect(page.getByText('18 cartas')).toBeVisible();
  expect(api.searches.at(-1)?.getAll('colors')).toEqual(['R']);

  await page.getByLabel('Ordenar por').selectOption({ label: 'Preço' });
  await expect(page).toHaveURL(/[?&]sort=price/);
  expect(api.searches.at(-1)?.get('sort')).toBe('price');
  expect(api.searches.at(-1)?.get('dir')).toBe('desc');

  // The link alone restores the whole search
  await page.reload();
  await expect(page.getByRole('combobox', { name: 'Buscar pelo nome da carta' })).toHaveValue(
    'lightning',
  );
  await expect(page.getByRole('button', { name: 'Vermelho', exact: true })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
  await expect(page.getByLabel('Ordenar por')).toHaveValue('price');
  await expect(page.getByText('18 cartas')).toBeVisible();
});

test('pages through the results', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/?q=lightning');
  await expect(page.getByText('81 cartas')).toBeVisible();

  await page
    .getByLabel('Páginas de resultados')
    .getByRole('button', { name: '2', exact: true })
    .click();

  await expect(page).toHaveURL(/[?&]page=2/);
  expect(api.searches.at(-1)?.get('page')).toBe('1');
});

test('goes back to the same results from a card', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning&colors=R');
  await page.getByRole('row', { name: /^Lightning Bolt/ }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');

  await page.getByRole('link', { name: 'Voltar aos resultados' }).click();

  await expect(page).toHaveURL(/\?q=lightning&colors=R/);
  await expect(page.getByRole('row', { name: /^Lightning Bolt/ })).toBeVisible();
});

test('shows the Scryfall attribution and the price disclaimer', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning');

  await expect(page.getByRole('contentinfo')).toContainText(
    'Dados e imagens de cartas fornecidos por',
  );
  await expect(
    page.getByRole('contentinfo').getByRole('link', { name: 'Scryfall' }),
  ).toHaveAttribute('href', 'https://scryfall.com');
  await expect(page.getByText(/Preços são estimativas do mercado americano/)).toBeVisible();
});

test('header: "Sobre" opens the about page, the beta notice is in the footer', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning');

  await expect(page.getByRole('link', { name: /Mana Bem, versão beta/ })).toBeVisible();
  await expect(page.getByRole('contentinfo')).toContainText('Versão beta');

  await page
    .getByRole('navigation', { name: 'Principal' })
    .getByRole('link', { name: 'Sobre' })
    .click();
  await expect(page).toHaveURL('/sobre');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Sobre o Mana Bem');
});

test('card detail: the header searches for another card', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.bolt.id}`);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');

  const field = page.getByRole('combobox', { name: 'Buscar outra carta' });
  await field.fill('lightning');
  await field.press('Enter');

  await expect(page).toHaveURL(/\/\?q=lightning$/);
  await expect(page.getByRole('row', { name: /^Lightning Bolt/ })).toBeVisible();
  expect(api.searches.at(-1)?.get('q')).toBe('lightning');
});

test('top of the search: welcome heading and the "Texto da carta" mode', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/');

  await expect(
    page.getByRole('heading', { level: 1, name: 'Pra você mandar bem no Magic' }),
  ).toBeVisible();

  await page.getByRole('button', { name: /^Texto( da carta)?$/ }).click();
  await expect(page.getByRole('button', { name: /^Texto( da carta)?$/ })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
  const field = page.getByRole('combobox', { name: 'Buscar no texto da carta' });
  await field.fill('transform');
  await field.press('Enter');

  await expect(page).toHaveURL(/[?&]text=transform/);
  expect(api.searches.at(-1)?.get('text')).toBe('transform');
  // Oracle mode never suggests names
  await expect(page.getByRole('listbox', { name: 'Sugestões' })).toBeHidden();
});

test('filters: the mana symbols pick colors and the tip explains the relation to them', async ({
  page,
}) => {
  const api = await mockApi(page);
  await page.goto('/?q=lightning');
  const filters = page.getByRole('complementary', { name: 'Filtros' });

  // Each color is its official mana symbol; Incolor is the C
  for (const [name, icon] of [
    ['Branco', 'ms-w'],
    ['Azul', 'ms-u'],
    ['Preto', 'ms-b'],
    ['Vermelho', 'ms-r'],
    ['Verde', 'ms-g'],
    ['Incolor', 'ms-c'],
  ] as const) {
    await expect(filters.getByRole('button', { name }).locator(`i.ms-cost.${icon}`)).toBeVisible();
  }

  await filters.getByRole('button', { name: 'Azul' }).click();
  await expect(filters.getByRole('button', { name: 'Azul' })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
  await expect(
    filters.getByText('Cartas azuis, inclusive as que também têm outras cores.'),
  ).toBeVisible();

  await filters
    .getByRole('combobox', { name: 'Relação com as cores' })
    .selectOption({ label: 'Cabe num deck dessas cores (Commander)' });
  await expect(filters.getByText(/Cartas que cabem num deck azul/)).toBeVisible();
  await expect(page).toHaveURL(/[?&]ident=at_most/);
  expect(api.searches.at(-1)?.get('identityMatch')).toBe('at_most');
});

test('filters: "Legal no formato" lists the most popular formats in Brazil first', async ({
  page,
}) => {
  const api = await mockApi(page);
  await page.goto('/?q=lightning');
  const format = page
    .getByRole('complementary', { name: 'Filtros' })
    .getByRole('combobox', { name: 'Legal no formato' });

  await expect(format.getByRole('option')).toHaveText([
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
  await format.selectOption({ label: 'Commander' });
  await expect(page).toHaveURL(/[?&]format=commander/);
  expect(api.searches.at(-1)?.get('format')).toBe('commander');
});

test('results: the count, the sort flips and each chip removes its filter', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/?q=lightning&colors=R&cmcMax=5');
  await expect(page.getByText('18 cartas encontradas')).toBeVisible();

  await page.getByLabel('Ordenar por').selectOption({ label: 'Preço' });
  const desc = page.getByRole('button', { name: 'Ordem decrescente' });
  await expect(desc).toHaveAttribute('aria-pressed', 'true');
  await page.getByRole('button', { name: 'Ordem crescente' }).click();
  await expect(page).toHaveURL(/[?&]dir=asc/);
  expect(api.searches.at(-1)?.get('dir')).toBe('asc');
  // Another sort goes back to its natural direction
  await page.getByLabel('Ordenar por').selectOption({ label: 'Nome' });
  await expect(page).not.toHaveURL(/dir=/);

  const chips = page.getByRole('list', { name: 'Filtros ativos' });
  await expect(chips.getByRole('listitem')).toHaveText(['Vermelho ×', 'CMC ≤ 5 ×']);
  await expect(chips.getByRole('listitem').first().locator('i.ms-cost.ms-r')).toBeVisible();
  await chips.getByRole('button', { name: 'Remover filtro de CMC' }).click();
  await expect(page).not.toHaveURL(/cmcMax/);
  await expect(page).toHaveURL(/[?&]colors=R/);
  expect(api.searches.at(-1)?.get('cmcMax')).toBeNull();
});

test('relevance has no direction to flip', async ({ page }) => {
  await mockApi(page);
  await page.goto('/?q=lightning');
  await expect(page.getByLabel('Ordenar por')).toHaveValue('relevance');
  await expect(page.getByRole('button', { name: 'Ordem crescente' })).toBeDisabled();
});

// ─── home page (mockup "Início") ───

test('home page: the brand, what the app does and the field, without searching', async ({
  page,
}) => {
  const api = await mockApi(page);
  await page.goto('/');

  const main = page.getByRole('main');
  await expect(
    main.getByRole('heading', { level: 1, name: 'Pra você mandar bem no Magic' }),
  ).toBeVisible();
  await expect(main.getByText(/Ache qualquer carta de Magic: The Gathering/)).toBeVisible();
  // The big logo is in the middle: the header keeps only the links
  await expect(page.getByRole('link', { name: /Mana Bem, versão beta/ })).toHaveCount(0);
  await expect(
    page.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Sobre' }),
  ).toBeVisible();
  // No filters, no results until something is searched
  await expect(page.getByRole('complementary', { name: 'Filtros' })).toHaveCount(0);
  await expect(page.getByRole('region', { name: 'Filtros avançados' })).toBeHidden();

  // A pause while typing does not leave the page: only Enter does
  const field = page.getByRole('combobox', { name: 'Buscar pelo nome da carta' });
  await field.fill('lightning');
  await page.waitForTimeout(900);
  await expect(page).toHaveURL('/');
  expect(api.searches).toHaveLength(0);

  await field.press('Enter');
  await expect(page).toHaveURL(/\/\?q=lightning$/);
  await expect(page.getByRole('row', { name: /^Lightning Bolt/ })).toBeVisible();
  await expect(page.getByRole('link', { name: /Mana Bem, versão beta/ })).toBeVisible();

  // "Back" returns to the home page, and so does the logo
  await page.goBack();
  await expect(page).toHaveURL('/');
  await expect(main.getByRole('heading', { name: 'Pra você mandar bem no Magic' })).toBeVisible();
  await page.goForward();
  await page.getByRole('link', { name: /Mana Bem, versão beta/ }).click();
  await expect(page).toHaveURL('/');
});

test('home page: "Filtros avançados" unfold and "Ver cartas" applies them', async ({ page }) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto('/');

  const toggle = page.getByRole('button', { name: 'Filtros avançados' });
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'true');
  const panel = page.getByRole('region', { name: 'Filtros avançados' });
  await panel.getByRole('button', { name: 'Vermelho' }).click();
  // Nothing is searched until "Ver cartas"
  expect(api.searches).toHaveLength(0);

  await panel.getByRole('button', { name: 'Ver cartas' }).click();
  await expect(page).toHaveURL(/\/\?colors=R$/);
  await expect(page.getByRole('complementary', { name: 'Filtros' })).toBeVisible();
  expect(api.searches.at(-1)?.getAll('colors')).toEqual(['R']);

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []))
    .toContainEqual({ name: 'advanced_filters_open', props: { from: 'home' } });
});

test('home page: "Ver cartas" with nothing marked lists every card by name', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/');

  await page.getByRole('button', { name: 'Filtros avançados' }).click();
  await page
    .getByRole('region', { name: 'Filtros avançados' })
    .getByRole('button', { name: 'Ver cartas' })
    .click();

  await expect(page).toHaveURL(/\/\?sort=name$/);
  await expect(page.getByLabel('Ordenar por')).toHaveValue('name');
  expect(api.searches.at(-1)?.get('sort')).toBe('name');
});

test('home page: clearing the last filter of a search without words goes back to it', async ({
  page,
}) => {
  await mockApi(page);
  await page.goto('/?colors=R');

  await page
    .getByRole('list', { name: 'Filtros ativos' })
    .getByRole('button', { name: /^Remover/ })
    .click();
  await expect(page).toHaveURL('/');
  await expect(
    page.getByRole('heading', { level: 1, name: 'Pra você mandar bem no Magic' }),
  ).toBeVisible();
});
