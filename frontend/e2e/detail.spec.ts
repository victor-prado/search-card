import { expect, test } from '@playwright/test';
import { CARDS, SYMBOLS_CARD, mockApi } from './mock-api';

// Detail screen for each way a card can have faces (PRD §3.2), on desktop and mobile.

test.beforeEach(async ({ page }) => {
  await mockApi(page);
});

test('single-faced card: image, artist credit, price trend and legality', async ({
  page,
}, info) => {
  await page.goto(`/cards/${CARDS.bolt.id}`);

  await expect(page).toHaveTitle(/Lightning Bolt/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
  await expect(page.getByRole('img', { name: /Lightning Bolt/ }).first()).toHaveAttribute(
    'src',
    CARDS.bolt.imageUrl,
  );
  await expect(page.getByText(`Ilustração: ${CARDS.bolt.artist}`)).toBeVisible();
  // One face only: no "Frente" / "Face 1" panels
  await expect(page.locator('article[aria-label]')).toHaveCount(0);

  await expect(page.getByText('não é preço de venda')).toBeVisible();
  // In reais, converted by the Banco Central's dollar, with the dollar beside it (proposal 009)
  const price = page.getByRole('region', { name: 'Preço estimado' });
  await expect(price).toContainText(/≈\sR\$\s4,38/);
  await expect(price).toContainText(/US\$\s0,87 · dólar a R\$\s5,04 em 22 de out\./);
  await expect(price).toContainText('Preço de hoje nos EUA');
  await expect(price).toContainText('convertido pelo dólar do Banco Central');
  // Only today's price: no period selector, no chart (proposal 010)
  await expect(price.getByRole('group', { name: 'Período' })).toHaveCount(0);
  await expect(price.locator('svg')).toHaveCount(0);

  const legality = page.getByRole('region', { name: 'Formatos' });
  // Only the formats most played, on paper and on MTG Arena, in the app's order: the fixture has
  // others (Oathbreaker, Penny Dreadful…) that stay out
  await expect(legality.getByRole('listitem')).toHaveCount(11);
  await expect(legality.getByText('Oathbreaker')).toHaveCount(0);
  const items = legality.getByRole('listitem');
  if (info.project.name === 'desktop') {
    // Three columns (proposal 015): a row per format, the status in words, the MTG Arena ones apart
    await expect(items.nth(0)).toHaveText(/^\s*Commander:\s*legal\s*$/);
    await expect(items.nth(2)).toHaveText(/^\s*Standard:\s*não legal\s*$/);
    await expect(items.nth(7)).toHaveText(/^\s*Historic:\s*banida\s*$/);
    await expect(items.nth(0).locator('svg')).toBeVisible();
    await expect(legality.getByRole('heading', { name: 'MTG Arena' })).toBeVisible();
    await expect(legality).toContainText('Legal em 7 de 11');
    await expect(legality.locator('.legal__legend')).toHaveCount(0);
    return;
  }
  // Pills in that order: legal and not legal said in text only to screen readers (the pill has ✓ / ✕),
  // banned in words, with a dashed outline
  await expect(items.nth(0)).toHaveText(/^\s*Commander: legal$/);
  await expect(items.nth(1)).toHaveText(/^\s*Pauper: legal$/);
  await expect(items.nth(2)).toHaveText(/^\s*Standard: não legal$/);
  await expect(items.nth(7)).toHaveText(/^\s*Historic · banida$/);
  await expect(items.nth(7)).toHaveCSS('border-top-style', 'dashed');
  await expect(items.nth(10)).toHaveText(/^\s*Brawl: legal$/);
  await expect(items.nth(0).locator('svg')).toBeVisible();
  await expect(legality.locator('.legal__legend')).toHaveText(/legal\s+não legal/);
});

test('a restricted format says so in words', async ({ page }, info) => {
  await page.route('**/api/cards/' + CARDS.delver.id, (route) =>
    route.fulfill({
      json: { ...CARDS.delver, legalities: { ...CARDS.delver.legalities, vintage: 'restricted' } },
      headers: { 'Access-Control-Allow-Origin': '*' },
    }),
  );
  await page.goto(`/cards/${CARDS.delver.id}`);

  await expect(
    page.getByRole('region', { name: 'Formatos' }).getByRole('listitem').nth(6),
  ).toHaveText(
    info.project.name === 'desktop'
      ? /^\s*Vintage:\s*restrita a 1 cópia\s*$/
      : /^\s*Vintage · restrita a 1 cópia$/,
  );
});

test('rulings: the first three, "Ver mais" for the rest; beside the formats and the price on desktop', async ({
  page,
}, info) => {
  await page.goto(`/cards/${CARDS.delver.id}`);

  const rulings = page.getByRole('region', { name: /Notas de regras/ });
  await expect(rulings.getByRole('heading', { level: 2 })).toHaveText('Notas de regras · 5');
  await expect(rulings).toContainText('Da Wizards of the Coast');
  const items = rulings.getByRole('listitem');
  await expect(items).toHaveCount(3);
  await expect(items.first()).toHaveText(
    /^22 de set\. de 2011\s*You may reveal the card even if it isn't an instant or sorcery card\.$/,
  );
  await expect(items.first().locator('[lang="en"]')).toHaveCount(1);

  const more = rulings.getByRole('button', { name: 'Ver mais 2 notas' });
  await expect(more).toHaveAttribute('aria-expanded', 'false');
  await more.click();
  await expect(items).toHaveCount(5);
  const less = rulings.getByRole('button', { name: 'Ver menos' });
  await expect(less).toHaveAttribute('aria-expanded', 'true');
  await less.click();
  await expect(items).toHaveCount(3);

  const legality = page.getByRole('region', { name: 'Formatos' });
  const price = page.getByRole('region', { name: 'Preço estimado' });
  const [r, l, p] = await Promise.all([rulings, legality, price].map((x) => x.boundingBox()));
  if (info.project.name === 'desktop') {
    // Three columns (proposal 015): the rulings in the text column, the formats and under them the
    // price in the rail at its right
    expect(r!.x + r!.width).toBeLessThanOrEqual(l!.x);
    expect(l!.y + l!.height).toBeLessThanOrEqual(p!.y);
    expect(Math.abs(l!.x - p!.x)).toBeLessThan(2);
    expect(Math.abs(l!.width - p!.width)).toBeLessThan(2);
  } else {
    // One under the other, full width: the formats, the rulings, the price
    expect(l!.y + l!.height).toBeLessThanOrEqual(r!.y);
    expect(r!.y + r!.height).toBeLessThanOrEqual(p!.y);
    expect(Math.abs(l!.width - p!.width)).toBeLessThan(2);
    expect(Math.abs(r!.width - p!.width)).toBeLessThan(2);
  }
  if (info.project.name !== 'desktop') await expect(rulings).toContainText('Só existem em inglês.');
});

test('a card without rulings has no rulings section', async ({ page }) => {
  await page.goto(`/cards/${CARDS.fireIce.id}`);

  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Formatos' })).toBeVisible();
  await expect(page.getByRole('region', { name: /Notas de regras/ })).toHaveCount(0);
});

test('in Portuguese the rulings stay in English, all shown when three or fewer', async ({
  page,
}) => {
  await page.goto(`/cards/${CARDS.bolt.id}?lang=pt`);

  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Raio');
  const rulings = page.getByRole('region', { name: /Notas de regras/ });
  await expect(rulings.getByRole('listitem')).toHaveCount(2);
  await expect(rulings).toContainText('Lightning Bolt can target any creature');
  await expect(rulings.getByRole('button')).toHaveCount(0);
});

// Phones too: the header has the field since proposal 012
test('the header field suggests another card and opens it', async ({ page }) => {
  await page.goto(`/cards/${CARDS.delver.id}`);

  const field = page.getByRole('combobox', { name: 'Buscar outra carta' });
  await field.pressSequentially('lightning b', { delay: 30 });
  const bolt = page
    .getByRole('listbox', { name: 'Sugestões' })
    .getByRole('option', { name: /^Lightning Bolt/ });
  await expect(bolt).toContainText('Instant');
  await bolt.click();

  await expect(page).toHaveURL(`/cards/${CARDS.bolt.id}`);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
  // A blank field on the new card
  await expect(field).toHaveValue('');
});

test('transform DFC: front and back panels, and the image flips', async ({ page }) => {
  const [front, back] = CARDS.delver.faces;
  await page.goto(`/cards/${CARDS.delver.id}`);

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(
    'Delver of Secrets // Insectile Aberration',
  );
  await expect(page.getByRole('article', { name: 'Frente: Delver of Secrets' })).toContainText(
    '1/1',
  );
  // Official symbols (mana-font): the front's cost, the back's color indicator
  const frontCost = page
    .getByRole('article', { name: 'Frente: Delver of Secrets' })
    .getByRole('img', { name: 'Custo de mana {U}' });
  await expect(frontCost.locator('i.ms.ms-cost.ms-u')).toBeVisible();
  await expect(
    page
      .getByRole('article', { name: 'Verso: Insectile Aberration' })
      .getByRole('img', { name: 'Indicador de cor: azul' }),
  ).toHaveClass(/ms-ci-u/);
  // The representative printing's set under the image; its rarity in the facts line under the title
  await expect(page.getByText(/Impressão representativa: INR/)).not.toContainText('Comum');
  const facts = page.getByRole('list', { name: 'Dados da carta' }).getByRole('listitem');
  await expect(facts).toHaveText([
    'Transform · duas faces',
    'Valor de mana 1',
    /^\s*Identidade\s*azul\s*$/,
    /Comum/,
  ]);

  const image = page.locator('img.detail__image');
  await expect(image).toHaveAttribute('src', front!.imageUrl!);
  await page.getByRole('button', { name: 'Ver verso' }).click();
  await expect(image).toHaveAttribute('src', back!.imageUrl!);
  await expect(page.getByRole('button', { name: 'Ver frente' })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
});

test('flip card: normal and flipped halves share one image', async ({ page }) => {
  await page.goto(`/cards/${CARDS.akki.id}`);

  await expect(page.getByRole('article', { name: 'Normal: Akki Lavarunner' })).toBeVisible();
  await expect(
    page.getByRole('article', { name: 'Invertida: Tok-Tok, Volcano Born' }),
  ).toBeVisible();
  await expect(page.locator('img.detail__image')).toHaveAttribute('src', CARDS.akki.imageUrl);
  await expect(page.getByRole('button', { name: 'Ver verso' })).toHaveCount(0);
});

test('adventure: the creature and its adventure', async ({ page }) => {
  await page.goto(`/cards/${CARDS.bonecrusher.id}`);

  await expect(page.getByRole('article', { name: 'Carta: Bonecrusher Giant' })).toContainText(
    '4/3',
  );
  await expect(page.getByRole('article', { name: 'Aventura: Stomp' })).toContainText(
    'Instant — Adventure',
  );
  await expect(page.getByRole('button', { name: 'Ver verso' })).toHaveCount(0);
});

test('split cards: one panel per part, even five of them', async ({ page }) => {
  await page.goto(`/cards/${CARDS.fireIce.id}`);
  await expect(page.getByRole('article', { name: 'Face 1: Fire' })).toBeVisible();
  await expect(page.getByRole('article', { name: 'Face 2: Ice' })).toContainText('Draw a card.');
  // Each part shows its own cost with the official symbols
  const fireCost = page
    .getByRole('article', { name: 'Face 1: Fire' })
    .getByRole('img', { name: 'Custo de mana {1}{R}' });
  await expect(fireCost.locator('i.ms-cost')).toHaveCount(2);
  await expect(fireCost.locator('i.ms-1 + i.ms-r')).toBeVisible();

  await page.goto(`/cards/${CARDS.whoWhat.id}`);
  const faces = page.locator('article[aria-label^="Face "]');
  await expect(faces).toHaveCount(5);
  await expect(faces.nth(4)).toHaveAccessibleName('Face 5: Why');
  await expect(page.getByRole('button', { name: 'Ver verso' })).toHaveCount(0);
});

test('unknown card: a not-found message and a way back to search', async ({ page }) => {
  await page.goto('/cards/does-not-exist');

  await expect(page.getByRole('alert')).toContainText('Carta não encontrada');
  await page.getByRole('main').getByRole('link', { name: 'Buscar cartas' }).last().click();
  await expect(page).toHaveURL('/');
});

test('double-faced card: the tip explains the flip, and the identity uses the official symbol', async ({
  page,
}) => {
  await page.goto(`/cards/${CARDS.delver.id}`);

  const tip = page.getByRole('complementary', { name: 'Dica' });
  await expect(tip).toContainText('esta carta tem duas faces. Use “Ver verso”');
  await page.getByRole('button', { name: 'Ver verso' }).click();
  await expect(tip).toContainText('Use “Ver frente”');

  const identity = page
    .getByRole('list', { name: 'Dados da carta' })
    .getByRole('listitem')
    .filter({ hasText: 'Identidade' });
  await expect(identity).toContainText('azul');
  await expect(identity.locator('i.ms.ms-cost.ms-u')).toBeVisible();
});

test('a card without a price says so', async ({ page }) => {
  // Registered after mockApi, so it answers first
  await page.route(
    (url) => url.pathname.startsWith(`/api/cards/${CARDS.bolt.id}`),
    (route) =>
      route.fulfill({
        headers: { 'access-control-allow-origin': '*' },
        contentType: 'application/json',
        body: JSON.stringify({ ...CARDS.bolt, priceUsd: null, priceBrl: null }),
      }),
  );
  await page.goto(`/cards/${CARDS.bolt.id}`);

  const price = page.getByRole('region', { name: 'Preço estimado' });
  await expect(price).toContainText('—');
  await expect(price).toContainText('não é preço de venda');
  // One face only: the type line sits under the title
  await expect(page.getByText('Instant', { exact: true })).toBeVisible();
});

// ─── Symbols in the text (proposal 011) ───────────────────

test('mana symbols in the text and the rulings are drawn, and named in Portuguese', async ({
  page,
}) => {
  await page.goto(`/cards/${SYMBOLS_CARD.id}`);
  const text = page.locator('.face__text');
  await expect(text).toHaveText(': Add .');
  await expect(text).not.toContainText('{');
  // The official symbol, in its round pip, as in the mana cost
  const tap = text.getByRole('img', { name: 'virar' });
  await expect(tap).toHaveClass(/\bms-tap\b/);
  await expect(tap).toHaveClass(/\bms-cost\b/);
  await expect(text.getByRole('img', { name: 'mana incolor' })).toHaveCount(2);
  await expect(text.getByRole('img', { name: 'virar' })).toHaveAttribute('lang', 'pt-BR');

  const rulings = page.getByRole('region', { name: /Notas de regras/ });
  await expect(rulings).not.toContainText('{2');
  await expect(
    rulings.getByRole('img', { name: '2 de mana genérica ou mana branca' }),
  ).toBeVisible();
  // Energy as printed on the card, without the round pip
  const energy = rulings.getByRole('img', { name: 'energia' });
  await expect(energy).toHaveClass(/ms-e/);
  await expect(energy).not.toHaveClass(/ms-cost/);
  // mana-font has no symbol for it: a grey pip with its text, never dropped
  await expect(rulings.getByRole('img', { name: 'mana branca ou azul ou vermelha' })).toHaveText(
    'WUR',
  );

  // The Portuguese printed text too
  await page
    .getByRole('group', { name: 'Idioma do texto' })
    .getByRole('button', { name: 'Português' })
    .click();
  await expect(text).toHaveText(': Adicione .');
  await expect(text.getByRole('img', { name: 'virar' })).toBeVisible();
  await expect(text.getByRole('img', { name: 'mana incolor' })).toHaveCount(2);
});

// ─── Portuguese (PRD §3.5) ───────────────────────────────

test('single-faced card in Portuguese: printed text, its own image and artist', async ({
  page,
}, testInfo) => {
  const raio = CARDS.bolt.translations.pt!;
  await page.goto(`/cards/${CARDS.bolt.id}`);
  const languages = page.getByRole('group', { name: 'Idioma do texto' });
  // English (Oracle) by default
  await expect(languages.getByRole('button', { name: 'Inglês' })).toHaveAttribute(
    'aria-pressed',
    'true',
  );
  await expect(page.getByText('Texto Oracle, com as erratas atuais')).toBeVisible();

  await languages.getByRole('button', { name: 'Português' }).click();

  await expect(page).toHaveURL(/[?&]lang=pt/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Raio');
  await expect(page.getByText(raio.printedText!)).toBeVisible();
  await expect(
    page.getByText(/^Texto impresso em português: pode não ter as erratas/),
  ).toBeVisible();
  // The Portuguese printing's image goes with its own artist (another one than the English printing's)
  await expect(page.locator('img.detail__image')).toHaveAttribute('src', raio.imageUrl!);
  await expect(page.getByText(`Ilustração: ${raio.artist}`)).toBeVisible();
  await expect(page.getByText(/Impressão em português: CLB · 2022/)).toBeVisible();
  if (testInfo.project.name === 'mobile') {
    // Phones: the Portuguese printing on its own line, below the artist, not wrapped after a dot
    const artist = await page.getByText(`Ilustração: ${raio.artist}`).boundingBox();
    const printing = await page.getByText(/Impressão em português/).boundingBox();
    expect(printing!.y).toBeGreaterThanOrEqual(artist!.y + artist!.height - 1);
  }
  // Never translated
  await expect(page.getByText('não é preço de venda')).toBeVisible();

  await languages.getByRole('button', { name: 'Inglês' }).click();
  await expect(page).not.toHaveURL(/lang=/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
  await expect(page.getByText(`Ilustração: ${CARDS.bolt.artist}`)).toBeVisible();
});

test('double-faced card in Portuguese: both faces, and the Portuguese images flip', async ({
  page,
}) => {
  const [front, back] = CARDS.delver.translations.pt!.faces;
  await page.goto(`/cards/${CARDS.delver.id}?lang=pt`);

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(
    'Investigador de Segredos // Aberração Insetídea',
  );
  await expect(
    page.getByRole('article', { name: 'Frente: Investigador de Segredos' }),
  ).toContainText('1/1');
  await expect(page.getByRole('article', { name: 'Verso: Aberração Insetídea' })).toContainText(
    'Voar',
  );

  const image = page.locator('img.detail__image');
  await expect(image).toHaveAttribute('src', front!.imageUrl!);
  await page.getByRole('button', { name: 'Ver verso' }).click();
  await expect(image).toHaveAttribute('src', back!.imageUrl!);
});

test('the language choice is remembered for the next card', async ({ page }) => {
  await page.goto(`/cards/${CARDS.bolt.id}`);
  await page
    .getByRole('group', { name: 'Idioma do texto' })
    .getByRole('button', { name: 'Português' })
    .click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Raio');

  await page.goto(`/cards/${CARDS.bonecrusher.id}`);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Gigante Esmaga-ossos // Pisar');
});

test('a Portuguese printing with only the names keeps the English text', async ({ page }) => {
  await page.goto(`/cards/${CARDS.fireIce.id}?lang=pt`);

  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Fogo // Gelo');
  await expect(page.getByText(/só traz o nome; o texto aparece em inglês/)).toBeVisible();
  await expect(page.getByRole('article', { name: /: Fogo$/ })).toContainText('Fire deals');
  // Scryfall only has a placeholder: the English image and artist stay
  await expect(page.locator('img.detail__image')).toHaveAttribute('src', CARDS.fireIce.imageUrl);
  await expect(page.getByText(`Ilustração: ${CARDS.fireIce.artist}`)).toBeVisible();
});

test('a card never printed in Portuguese says so, without a language switch', async ({ page }) => {
  await page.goto(`/cards/${CARDS.akki.id}?lang=pt`);

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(CARDS.akki.name);
  await expect(
    page.getByText('Esta carta não foi impressa em português.', { exact: false }),
  ).toBeVisible();
  await expect(page.getByRole('group', { name: 'Idioma do texto' })).toHaveCount(0);
});
