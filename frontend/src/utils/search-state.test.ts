import { describe, expect, it } from 'vitest';
import {
  activeFilterChips,
  advancedSearch,
  advancedSearchStart,
  effectiveSort,
  emptyResult,
  colorScopeHint,
  emptyFilters,
  emptyState,
  filterCount,
  fromQuery,
  isHome,
  removeChip,
  resultCountLabel,
  searchSummary,
  sortDirection,
  sortOptions,
  toQuery,
  toSearchParams,
  toggleColor,
  toggleRarity,
  withDirection,
  withSort,
  type SearchState,
} from './search-state';

const state = (patch: Partial<SearchState> = {}, filters = {}): SearchState => ({
  ...emptyState(),
  ...patch,
  filters: { ...emptyFilters(), ...filters },
});

describe('search state ↔ query string', () => {
  it('round-trips every field', () => {
    const s = state(
      { mode: 'oracle', query: 'draw a card', sort: 'price', dir: 'asc', page: 2 },
      {
        colors: ['U', 'R'],
        colorScope: 'identity_exact',
        type: 'Creature',
        cmcMin: 0,
        cmcMax: 5,
        rarities: ['rare', 'mythic'],
        format: 'modern',
      },
    );

    const query = toQuery(s);

    expect(query).toEqual({
      text: 'draw a card',
      colors: 'UR',
      ident: 'exact',
      type: 'Creature',
      cmcMin: '0',
      cmcMax: '5',
      rarity: 'rare,mythic',
      format: 'modern',
      sort: 'price',
      dir: 'asc',
      page: '3',
    });
    expect(fromQuery(query as Record<string, string>)).toEqual(s);
  });

  it('leaves defaults out', () => {
    expect(toQuery(emptyState())).toEqual({});
    expect(toQuery(state({ query: 'bolt' }))).toEqual({ q: 'bolt' });
    expect(toQuery(state({ mode: 'oracle' }))).toEqual({ mode: 'oracle' });
  });

  it('ignores malformed values', () => {
    expect(
      fromQuery({
        colors: 'UXq',
        ident: 'nope',
        cmcMin: '-1',
        cmcMax: 'abc',
        rarity: 'rare,legendary',
        format: 'Modern; drop',
        sort: 'random',
        dir: 'up',
        page: '0',
      }),
    ).toEqual(state({}, { colors: ['U'], rarities: ['rare'] }));
  });

  it('keeps colorless alone and treats every rarity as no filter', () => {
    expect(
      fromQuery({ colors: 'cu', rarity: 'common,uncommon,rare,mythic' }).filters,
    ).toMatchObject({
      colors: ['C'],
      rarities: [],
    });
  });
});

describe('toSearchParams', () => {
  it('sends the colors as colors, or as identity with its match', () => {
    expect(toSearchParams(state({}, { colors: ['U'] }))).toMatchObject({ colors: ['U'] });
    expect(
      toSearchParams(state({}, { colors: ['U'], colorScope: 'identity_at_most' })),
    ).toMatchObject({
      identity: ['U'],
      identityMatch: 'at_most',
    });
    expect(
      toSearchParams(state({}, { colors: ['U'], colorScope: 'identity_exact' })),
    ).toMatchObject({
      identity: ['U'],
      identityMatch: 'exact',
    });
  });

  it('searches the name or the oracle text', () => {
    expect(toSearchParams(state({ query: ' bolt ' }))).toEqual({ q: 'bolt', page: 0, size: 20 });
    expect(toSearchParams(state({ mode: 'oracle', query: 'flying' }), 5)).toEqual({
      text: 'flying',
      page: 0,
      size: 5,
    });
  });

  it('picks a natural direction and drops relevance without a name query', () => {
    expect(toSearchParams(state({ sort: 'price' }))).toMatchObject({ sort: 'price', dir: 'desc' });
    expect(toSearchParams(state({ sort: 'name' }))).toMatchObject({ sort: 'name', dir: 'asc' });
    expect(toSearchParams(state({ sort: 'price', dir: 'asc' }))).toMatchObject({
      sort: 'price',
      dir: 'asc',
    });
    // A flipped default sort has to be named
    expect(toSearchParams(state({ dir: 'desc' }))).toMatchObject({ sort: 'name', dir: 'desc' });
    expect(toSearchParams(state({ query: 'bolt', dir: 'desc' }))).not.toHaveProperty('dir');
    expect(toSearchParams(state({ sort: 'relevance', query: 'bolt' }))).toMatchObject({
      sort: 'relevance',
    });
    expect(
      toSearchParams(state({ sort: 'relevance', mode: 'oracle', query: 'x' })),
    ).not.toHaveProperty('sort');
  });
});

describe('sort', () => {
  it('offers relevance only with a name query', () => {
    expect(sortOptions(state())).toEqual(['name', 'cmc', 'price', 'released']);
    expect(sortOptions(state({ query: 'bolt' }))[0]).toBe('relevance');
    expect(effectiveSort(state())).toBe('name');
    expect(effectiveSort(state({ query: 'bolt' }))).toBe('relevance');
    expect(effectiveSort(state({ mode: 'oracle', query: 'x', sort: 'relevance' }))).toBe('name');
  });

  it('goes back to the natural direction when the sort changes', () => {
    expect(withSort(state({ dir: 'asc' }), 'price')).toEqual({ sort: 'price', dir: null });
    expect(withSort(state({ query: 'bolt' }), 'relevance')).toEqual({ sort: null, dir: null });
    expect(withSort(state(), 'name')).toEqual({ sort: null, dir: null });
  });

  it('keeps only a flipped direction', () => {
    expect(withDirection(state({ sort: 'price' }), 'asc')).toEqual({ dir: 'asc' });
    expect(withDirection(state({ sort: 'price' }), 'desc')).toEqual({ dir: null });
    expect(sortDirection(state({ sort: 'price' }))).toBe('desc');
    expect(sortDirection(state({ sort: 'price', dir: 'asc' }))).toBe('asc');
  });
});

describe('labels and toggles', () => {
  it('describes the active filters like the mockup', () => {
    const s = state(
      { mode: 'oracle', query: 'transform' },
      { colors: ['U'], cmcMin: 0, cmcMax: 5, format: 'modern' },
    );
    expect(activeFilterChips(s).map((c) => c.label)).toEqual([
      'Texto contém “transform”',
      'Azul',
      'CMC 0–5',
      'Legal em Modern',
    ]);
    expect(activeFilterChips(s)[1]).toMatchObject({
      colors: ['U'],
      removeLabel: 'Remover filtro Azul',
    });
    expect(filterCount(s.filters)).toBe(3);
    expect(
      activeFilterChips(
        state(
          {},
          {
            colors: ['W', 'U'],
            colorScope: 'identity_at_most',
            cmcMax: 2,
            rarities: ['rare', 'mythic'],
          },
        ),
      ).map((c) => c.label),
    ).toEqual(['Identidade no máximo Branco e Azul', 'CMC ≤ 2', 'Rara ou Mítica']);
  });

  it('removes one filter per chip', () => {
    const s = state(
      { mode: 'oracle', query: 'transform' },
      { colors: ['U'], colorScope: 'identity_exact', cmcMin: 0, cmcMax: 5, format: 'modern' },
    );
    expect(removeChip(s, 'text')).toEqual({ query: '' });
    expect(removeChip(s, 'colors').filters).toMatchObject({ colors: [], colorScope: 'colors' });
    expect(removeChip(s, 'cmc').filters).toMatchObject({
      cmcMin: null,
      cmcMax: null,
      format: 'modern',
    });
    expect(removeChip(s, 'format').filters).toMatchObject({ format: null, cmcMax: 5 });
  });

  it('counts the results', () => {
    expect(resultCountLabel(6)).toBe('6 cartas encontradas');
    expect(resultCountLabel(1)).toBe('1 carta encontrada');
    expect(resultCountLabel(1234)).toBe('1.234 cartas encontradas');
    expect(resultCountLabel(0)).toBe('Nenhuma carta encontrada');
  });

  it('toggles colors in WUBRG order, with colorless exclusive', () => {
    expect(toggleColor(['R'], 'U')).toEqual(['U', 'R']);
    expect(toggleColor(['U', 'R'], 'U')).toEqual(['R']);
    expect(toggleColor(['U'], 'C')).toEqual(['C']);
    expect(toggleColor(['C'], 'G')).toEqual(['G']);
  });

  it('toggles rarities, with all checked meaning no filter', () => {
    expect(toggleRarity([], 'common')).toEqual(['uncommon', 'rare', 'mythic']);
    expect(toggleRarity(['uncommon', 'rare', 'mythic'], 'common')).toEqual([]);
    expect(toggleRarity(['rare'], 'rare')).toEqual(['rare']); // the last box stays checked
  });
});

describe('colorScopeHint', () => {
  it('says what the marked colors find with each option', () => {
    expect(colorScopeHint('colors', ['U'])).toBe(
      'Cartas azuis, inclusive as que também têm outras cores.',
    );
    expect(colorScopeHint('colors', ['W', 'U', 'B'])).toBe(
      'Cartas brancas, azuis e pretas, inclusive as que também têm outras cores.',
    );
    expect(colorScopeHint('identity_at_most', ['U', 'R'])).toBe(
      'Cartas que cabem num deck azul e vermelho: nenhuma cor fora dessas, incolores incluídas.',
    );
    expect(colorScopeHint('identity_exact', ['G'])).toBe(
      'Cartas com identidade exatamente verde: nem mais, nem menos.',
    );
  });

  it('covers colorless and no color marked', () => {
    expect(colorScopeHint('colors', ['C'])).toBe('Cartas incolores.');
    expect(colorScopeHint('identity_at_most', ['C'])).toMatch(/identidade incolor/);
    expect(colorScopeHint('colors', [])).toMatch(/^Marque cores/);
  });
});

describe('loading and empty states', () => {
  it('sums up what is being looked for', () => {
    expect(searchSummary(state({ mode: 'oracle', query: 'draw a card' }))).toBe(
      'Cartas com “draw a card” no texto',
    );
    expect(searchSummary(state({ query: 'bolt' }))).toBe('Cartas com “bolt” no nome');
    expect(searchSummary(state({}, { colors: ['U'] }))).toBe('Cartas com esses filtros');
    expect(searchSummary(state())).toBe('Todas as cartas');
  });

  it('explains an empty result and offers the other mode', () => {
    expect(emptyResult(state({ query: 'xyzzy dragão' }))).toEqual({
      text: 'Nenhuma carta com o nome “xyzzy dragão”. Confira a grafia, tente só uma parte do nome ou procure no texto das cartas.',
      switchTo: 'oracle',
    });
    expect(emptyResult(state({ mode: 'oracle', query: 'xyzzy' }, { format: 'modern' }))).toEqual({
      text: 'Nenhuma carta com “xyzzy” no texto. Confira a grafia, use menos palavras ou procure pelo nome. Os filtros também podem estar escondendo cartas.',
      switchTo: 'name',
    });
    expect(emptyResult(state({}, { cmcMin: 99 })).switchTo).toBeNull();
  });
});

describe('home page', () => {
  it('is the state with nothing typed, filtered or sorted', () => {
    expect(isHome(fromQuery({}))).toBe(true);
    // Picking the mode, a relation with no colors or a page does not leave it
    expect(isHome(fromQuery({ mode: 'oracle' }))).toBe(true);
    expect(isHome(fromQuery({ ident: 'exact', page: '2' }))).toBe(true);
    expect(isHome(fromQuery({ q: '  ' }))).toBe(true);
  });

  it('is left by words, a filter or a sort', () => {
    expect(isHome(fromQuery({ q: 'bolt' }))).toBe(false);
    expect(isHome(fromQuery({ text: 'draw a card' }))).toBe(false);
    expect(isHome(fromQuery({ colors: 'R' }))).toBe(false);
    expect(isHome(fromQuery({ format: 'modern' }))).toBe(false);
    expect(isHome(fromQuery({ sort: 'name' }))).toBe(false);
  });
});

describe('advanced search from the card detail', () => {
  const previous = state(
    { mode: 'oracle', query: 'draw a card', sort: 'price', dir: 'asc', page: 3 },
    { colors: ['U'], format: 'commander' },
  );

  it('starts from the filters and sort of the search the card came from, by name, with the typed words', () => {
    const start = advancedSearchStart(previous, '  bolt ');
    expect(start).toEqual(
      state(
        { mode: 'name', query: 'bolt', sort: 'price', dir: 'asc' },
        { colors: ['U'], format: 'commander' },
      ),
    );
  });

  it('starts empty when the card was opened by a link', () => {
    expect(advancedSearchStart(null, '')).toEqual(emptyState());
  });

  it('applies the chosen filters, on the first page', () => {
    const next = advancedSearch(advancedSearchStart(previous, ''), {
      filters: { ...emptyFilters(), colors: ['R'] },
    });
    expect(toQuery(next)).toEqual({ colors: 'R', sort: 'price', dir: 'asc' });
  });

  it('keeps the typed name along with the filters', () => {
    const next = advancedSearch(advancedSearchStart(null, 'raio'), {
      filters: { ...emptyFilters(), format: 'pauper' },
    });
    expect(toQuery(next)).toEqual({ q: 'raio', format: 'pauper' });
  });

  it('with nothing typed, marked or sorted, lists every card by name instead of the home page', () => {
    const next = advancedSearch(advancedSearchStart(null, ''), { filters: emptyFilters() });
    expect(toQuery(next)).toEqual({ sort: 'name' });
  });
});
