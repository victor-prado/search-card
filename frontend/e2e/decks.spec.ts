import { expect, test } from '@playwright/test';
import { CARDS, DECKS, TOURNAMENTS, mockApi } from './mock-api';

// The tournament decks (proposta 016): the "Em torneios" section of the card detail and the deck page, desktop and
// phone, against decks captured after a real Magic Online sync.

const section = (page: import('@playwright/test').Page) =>
  page.getByRole('region', { name: 'Em torneios' });

test('a card played lately shows how much, by format, and its newest decks', async ({ page }) => {
  await mockApi(page);
  await page.goto(`/cards/${CARDS.bolt.id}`);

  const s = section(page);
  await expect(s).toBeVisible();
  const formats = s.getByRole('listitem').filter({ hasText: 'dos decks' });
  await expect(formats).toHaveCount(TOURNAMENTS.bolt.formats.length);
  await expect(formats.first()).toContainText(/Pauper\s*26%\s*dos decks · 3,6 cópias em média/);
  await expect(s.getByRole('link')).toHaveCount(TOURNAMENTS.bolt.decks.length);
  await expect(s.getByRole('link').first()).toContainText('Pauper League');
  await expect(s.getByRole('link').first()).toContainText('5-0');
  await expect(s).toContainText('sem o nome de quem jogou');
});

test('a card nobody played has no section', async ({ page }) => {
  await mockApi(page);
  await page.goto(`/cards/${CARDS.delver.id}`);

  await expect(page.getByRole('region', { name: 'Preço estimado' })).toBeVisible();
  await expect(section(page)).toHaveCount(0);
});

test('a deck opened from the card points back to it and marks it in the list', async ({ page }) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.bolt.id}`);

  await section(page).getByRole('link').first().click();
  await expect(page).toHaveURL(new RegExp(`/decks/${DECKS.league.id}\\?carta=${CARDS.bolt.id}$`));
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Pauper League · 5-0');
  await expect(page).toHaveTitle(/^Pauper League · 5-0 · /);
  const bolt = page.getByRole('listitem').filter({ hasText: 'Lightning Bolt' });
  await expect(bolt).toContainText('(a carta de onde você veio)');
  await expect(page.getByRole('region', { name: /Deck principal/ })).toContainText(
    'Criaturas · 20',
  );
  await expect(page.getByRole('region', { name: /Sideboard/ })).toBeVisible();
  await expect(page.getByRole('link', { name: /Ver no Magic Online/ })).toHaveAttribute(
    'href',
    DECKS.league.event.url,
  );

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []))
    .toEqual(
      expect.arrayContaining([
        { name: 'tournament_section_view', props: { format: 'pauper' } },
        { name: 'deck_open', props: { from: 'card' } },
      ]),
    );

  await page.getByRole('link', { name: 'Voltar para Lightning Bolt' }).click();
  await expect(page).toHaveURL(new RegExp(`/cards/${CARDS.bolt.id}$`));
});

test('a deck opened by a link: the place in the title, the price in reais and a new search', async ({
  page,
}) => {
  await mockApi(page);
  await page.goto(`/decks/${DECKS.challenge.id}`);

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(
    'Pauper Challenge 32 · 4º lugar',
  );
  await expect(page.getByText('60 cartas · 15 no sideboard')).toBeVisible();
  const price = page.getByRole('region', { name: 'Preço estimado do deck' });
  await expect(price).toContainText(/≈\s*R\$\s*378,55/);
  await expect(price).toContainText('1 carta sem preço ficou de fora');
  await expect(page.getByRole('link', { name: 'Buscar cartas' })).toBeVisible();
});

test('an unknown deck says so', async ({ page }) => {
  await mockApi(page);
  await page.goto('/decks/123456789');

  await expect(page.getByRole('heading', { name: 'Deck não encontrado' })).toBeVisible();
});

test('the card preview follows the mouse and the keyboard, only with room beside the list', async ({
  page,
}, info) => {
  await mockApi(page);
  await page.goto(`/decks/${DECKS.league.id}?carta=${CARDS.bolt.id}`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  const preview = page.locator('.deck__preview img');

  if (info.project.name === 'mobile') {
    // A phone has no room for it: no preview, and no image asked for
    await expect(preview).toHaveCount(0);
    return;
  }
  const card = (name: string) => DECKS.league.cards.find((c) => c.name === name)!;
  // First the card the deck was opened from
  await expect(preview).toHaveAttribute('src', card('Lightning Bolt').imageUrl!);
  const other = DECKS.league.cards.find((c) => !c.sideboard && c.name !== 'Lightning Bolt')!;
  await page.getByRole('link', { name: other.name, exact: true }).first().hover();
  await expect(preview).toHaveAttribute('src', other.imageUrl!);
  const side = DECKS.league.cards.find((c) => c.sideboard)!;
  await page.getByRole('link', { name: side.name, exact: true }).last().focus();
  await expect(preview).toHaveAttribute('src', side.imageUrl!);
});

// Commander (proposta 017): cEDH decks from TopDeck.gg, captured after a real sync.

test('a commander shows how often it leads, with whom it is played and the credit to TopDeck.gg', async ({
  page,
}) => {
  await mockApi(page);
  await page.goto(`/cards/${CARDS.kinnan.id}`);

  const s = section(page);
  await expect(s).toContainText('Últimas 4 semanas no TopDeck.gg');
  const commander = s.getByRole('listitem').filter({ hasText: 'dos decks de cEDH' });
  await expect(commander).toContainText(/Commander\s*23%\s*dos decks de cEDH/);
  await expect(commander).toContainText('Comandante em 8% dos decks · melhor resultado:');
  await expect(commander.getByRole('link', { name: '1º de 72 jogadores' })).toHaveAttribute(
    'href',
    `/decks/${TOURNAMENTS.kinnan.formats[0]!.commanding!.best.id}?carta=${CARDS.kinnan.id}`,
  );
  await expect(commander).toContainText('Nas 99 de outros, mais com');
  await expect(commander.getByRole('link', { name: 'Sisay' })).toBeVisible();

  const first = s.getByRole('link', { name: /Hobby Quest/ });
  await expect(first).toContainText('comandante');
  await expect(s.getByRole('link', { name: /com Thrasios e Tymna the Weaver/ })).toBeVisible();
  await expect(s.getByRole('link', { name: 'TopDeck.gg' })).toHaveAttribute(
    'href',
    'https://topdeck.gg',
  );
});

test('a cEDH deck: the commander apart, its price counted and the link to the tournament', async ({
  page,
}) => {
  await page.clock.install();
  const api = await mockApi(page);
  await page.goto(`/cards/${CARDS.kinnan.id}`);

  await section(page)
    .getByRole('link', { name: /Hobby Quest/ })
    .click();
  await expect(page).toHaveURL(new RegExp(`/decks/${DECKS.cedh.id}\\?carta=${CARDS.kinnan.id}$`));
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(/Hobby Quest · 4º lugar/);
  await expect(page.getByText('Commander (cEDH)', { exact: true })).toBeVisible();
  await expect(page.getByText('100 cartas', { exact: true })).toBeVisible();

  const leaders = page.getByRole('region', { name: 'Comandante' });
  await expect(leaders.getByRole('link', { name: /Kinnan, Bonder Prodigy/ })).toBeVisible();
  await expect(page.getByRole('region', { name: /Deck principal/ })).toContainText('99');
  await expect(
    page.getByRole('region', { name: /Deck principal/ }).getByRole('link', { name: /Kinnan/ }),
  ).toHaveCount(0);
  await expect(page.getByRole('region', { name: /Sideboard/ })).toHaveCount(0);

  await expect(page.getByRole('region', { name: 'Preço estimado do deck' })).toContainText(
    'com os comandantes',
  );
  await expect(page.getByRole('link', { name: /Ver o torneio no TopDeck.gg/ })).toHaveAttribute(
    'href',
    DECKS.cedh.event.url,
  );
  await expect(page.getByText(/Dados fornecidos por/)).toBeVisible();

  await page.clock.runFor(31_000);
  await expect
    .poll(() => api.usage.flatMap((report) => report.events ?? []))
    .toEqual(
      expect.arrayContaining([
        { name: 'tournament_section_view', props: { format: 'commander' } },
        { name: 'deck_open', props: { from: 'card' } },
      ]),
    );
});
