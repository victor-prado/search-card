import { describe, expect, it } from 'vitest';
import {
  activeFilterLabels,
  colorScopeHint,
  emptyFilters,
  emptyState,
  filterCount,
  fromQuery,
  toQuery,
  toSearchParams,
  toggleColor,
  toggleRarity,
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
      { mode: 'oracle', query: 'draw a card', sort: 'price', page: 2 },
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
    expect(toSearchParams(state({ sort: 'relevance', query: 'bolt' }))).toMatchObject({
      sort: 'relevance',
    });
    expect(
      toSearchParams(state({ sort: 'relevance', mode: 'oracle', query: 'x' })),
    ).not.toHaveProperty('sort');
  });
});

describe('labels and toggles', () => {
  it('describes the active filters like the mockup', () => {
    const s = state(
      { mode: 'oracle', query: 'transform' },
      { colors: ['U'], cmcMin: 0, cmcMax: 5, format: 'modern' },
    );
    expect(activeFilterLabels(s)).toEqual([
      'Oracle contém “transform”',
      'Azul',
      'CMC 0–5',
      'Legal em Modern',
    ]);
    expect(filterCount(s.filters)).toBe(3);
    expect(
      activeFilterLabels(
        state(
          {},
          {
            colors: ['W', 'U'],
            colorScope: 'identity_at_most',
            cmcMax: 2,
            rarities: ['rare', 'mythic'],
          },
        ),
      ),
    ).toEqual(['Identidade no máximo Branco e Azul', 'CMC ≤ 2', 'Rara ou Mítica']);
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
