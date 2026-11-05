import { expect, test, type Page } from '@playwright/test';
import { CARDS, mockApi } from './mock-api';

// "Busca avançada" in the card detail header (proposal 012): on the desktop, the home page's panel
// below the header; on phones, the search's filter sheet. It starts from the search the card was
// opened from, and "Ver cartas" / "Ver N resultados" opens a new search, "back" returning to the card.

/** Opens Lightning Bolt from a search for red cards legal in Commander. */
async function openFromSearch(page: Page, mobile: boolean) {
  await page.goto('/?q=lightning&colors=R&format=commander');
  if (mobile)
    await page
      .getByRole('link', { name: /^Lightning Bolt/ })
      .first()
      .click();
  else await page.getByRole('row', { name: /^Lightning Bolt/ }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
}

test.describe('desktop', () => {
  test.beforeEach(({}, info) => {
    test.skip(info.project.name !== 'desktop', 'the panel is the desktop layout');
  });

  test('starts from the search the card came from; "Ver cartas" opens it, and "back" returns', async ({
    page,
  }) => {
    await page.clock.install();
    const api = await mockApi(page);
    await openFromSearch(page, false);

    const toggle = page.getByRole('button', { name: 'Busca avançada' });
    await expect(toggle).toHaveAttribute('aria-expanded', 'false');
    await toggle.click();
    await expect(toggle).toHaveAttribute('aria-expanded', 'true');

    const panel = page.getByRole('region', { name: 'Busca avançada' });
    await expect(panel).toContainText(
      'Começa com os filtros da busca de onde você veio: Vermelho · Legal em Commander.',
    );
    await expect(panel.getByRole('button', { name: 'Vermelho' })).toHaveAttribute(
      'aria-pressed',
      'true',
    );
    await expect(panel.getByLabel('Legal no formato')).toHaveValue('commander');

    // Changing the draft searches nothing until "Ver cartas"
    const searches = api.searches.length;
    await panel.getByRole('button', { name: 'Azul' }).click();
    expect(api.searches).toHaveLength(searches);

    // The name typed in the header field goes along
    await page.getByRole('combobox', { name: 'Buscar outra carta' }).fill('bolt');
    await panel.getByRole('button', { name: 'Ver cartas' }).click();

    await expect(page).toHaveURL('/?q=bolt&colors=UR&format=commander');
    expect(api.searches.at(-1)?.get('q')).toBe('bolt');
    await expect(panel).toBeHidden();

    await page.goBack();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');

    await page.clock.runFor(31_000);
    await expect
      .poll(() => api.usage.flatMap((report) => report.events ?? []))
      .toContainEqual({ name: 'advanced_filters_open', props: { from: 'card' } });
  });

  test('opened by a link, starts empty; "Ver cartas" with nothing lists every card by name', async ({
    page,
  }) => {
    await mockApi(page);
    await page.goto(`/cards/${CARDS.bolt.id}`);
    await page.getByRole('button', { name: 'Busca avançada' }).click();

    const panel = page.getByRole('region', { name: 'Busca avançada' });
    await expect(panel).not.toContainText('Começa com os filtros');
    await expect(panel.getByRole('button', { name: 'Vermelho' })).toHaveAttribute(
      'aria-pressed',
      'false',
    );
    await panel.getByRole('button', { name: 'Ver cartas' }).click();
    await expect(page).toHaveURL('/?sort=name');
  });

  test('Esc closes the panel and gives the focus back to the button; so does a click outside', async ({
    page,
  }) => {
    await mockApi(page);
    await page.goto(`/cards/${CARDS.bolt.id}`);
    const toggle = page.getByRole('button', { name: 'Busca avançada' });
    const panel = page.getByRole('region', { name: 'Busca avançada' });

    await toggle.click();
    await panel.getByRole('button', { name: 'Verde' }).click();
    await page.keyboard.press('Escape');
    await expect(panel).toBeHidden();
    await expect(toggle).toBeFocused();
    await expect(toggle).toHaveAttribute('aria-expanded', 'false');

    await toggle.click();
    await expect(panel).toBeVisible();
    // Each opening starts over: the draft left behind is gone
    await expect(panel.getByRole('button', { name: 'Verde' })).toHaveAttribute(
      'aria-pressed',
      'false',
    );
    await page.getByRole('contentinfo').click();
    await expect(panel).toBeHidden();
  });
});

test.describe('mobile', () => {
  test.beforeEach(({}, info) => {
    test.skip(info.project.name !== 'mobile', 'the new header and the sheet are the phone layout');
  });

  test('the header: the symbol goes home, the field and the button, at the same height', async ({
    page,
  }) => {
    await mockApi(page);
    await page.goto('/?q=lightning');
    const header = page.getByRole('banner');
    const heightOnSearch = (await header.boundingBox())?.height;

    await page
      .getByRole('link', { name: /^Lightning Bolt/ })
      .first()
      .click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
    await expect(header.getByRole('combobox', { name: 'Buscar outra carta' })).toBeVisible();
    await expect(header.getByRole('button', { name: 'Busca avançada' })).toBeVisible();
    // No old "Busca" link in the header: the way back is at the top of the page
    await expect(header.getByRole('link', { name: 'Busca', exact: true })).toHaveCount(0);
    await expect(
      page.getByRole('main').getByRole('link', { name: 'Voltar aos resultados' }),
    ).toBeVisible();
    // The same height as on the search: a header that changes height makes QLayout re-measure
    expect((await header.boundingBox())?.height).toBe(heightOnSearch);

    // Enter in the field searches by name
    await header.getByRole('combobox', { name: 'Buscar outra carta' }).fill('raio');
    await page.keyboard.press('Enter');
    await expect(page).toHaveURL('/?q=raio');

    await page.goBack();
    await header.getByRole('link', { name: /Mana Bem, versão beta/ }).click();
    await expect(page).toHaveURL('/');
  });

  test('the button opens the sheet as "Busca avançada", from the search the card came from', async ({
    page,
  }) => {
    const api = await mockApi(page);
    await openFromSearch(page, true);

    await page.getByRole('button', { name: 'Busca avançada' }).click();
    const sheet = page.getByRole('dialog');
    await expect(sheet.getByRole('heading', { name: 'Busca avançada' })).toBeVisible();
    await expect(sheet.getByRole('button', { name: 'Fechar busca avançada' })).toBeVisible();
    await expect(sheet.getByRole('button', { name: 'Vermelho' })).toHaveAttribute(
      'aria-pressed',
      'true',
    );

    // A live count of the draft, then a new search with it
    await sheet.getByRole('button', { name: 'Limpar' }).click();
    await sheet.getByRole('button', { name: 'Vermelho' }).click();
    await expect(sheet.getByRole('button', { name: 'Ver 18 resultados' })).toBeVisible();
    await sheet.getByRole('button', { name: 'Ver 18 resultados' }).click();

    await expect(sheet).toBeHidden();
    await expect(page).toHaveURL('/?colors=R');
    expect(api.searches.at(-1)?.getAll('colors')).toEqual(['R']);

    await page.goBack();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lightning Bolt');
  });
});
