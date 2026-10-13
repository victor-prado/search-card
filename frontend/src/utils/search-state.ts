import type { LocationQuery, LocationQueryRaw } from 'vue-router';
import type { CardSort, ColorFilterValue, Rarity, SearchParams } from '@/types/api';
import { RARITY_LABELS, colorList, formatLabel } from './format';

/**
 * The search screen's state, kept in the route's query string (arquitetura §5.2) so a search can be
 * shared by link and the back button restores it. This module converts between that state, the URL
 * and the API parameters; it has no Vue or network code.
 */

/** Which field the search box searches (the mockup's "Nome da carta" / "Texto Oracle" toggle). */
export type SearchMode = 'name' | 'oracle';

/**
 * What the color buttons filter, picked in "Relação com as cores": the card's colors (*Tem essas
 * cores* — Scryfall's `c:`), or its color identity with at most / exactly the marked colors (`id:`).
 */
export type ColorScope = 'colors' | 'identity_at_most' | 'identity_exact';

export interface SearchFilters {
  colors: ColorFilterValue[];
  colorScope: ColorScope;
  type: string;
  cmcMin: number | null;
  cmcMax: number | null;
  /** Empty = every rarity (the mockup starts with all boxes checked). */
  rarities: Rarity[];
  /** Scryfall format key; the card must be legal in it. */
  format: string | null;
}

export interface SearchState {
  mode: SearchMode;
  query: string;
  filters: SearchFilters;
  /** `null` = the API default: relevance with a name query, name otherwise. */
  sort: CardSort | null;
  /** Zero-based. */
  page: number;
}

/** Color buttons in display order; C (colorless) excludes the others. */
export const COLOR_OPTIONS: readonly ColorFilterValue[] = ['W', 'U', 'B', 'R', 'G', 'C'];

/** Options of the "Relação com as cores" select (mockup). */
export const COLOR_SCOPE_LABELS: Record<ColorScope, string> = {
  colors: 'Tem essas cores',
  identity_at_most: 'Cabe num deck dessas cores (Commander)',
  identity_exact: 'É exatamente dessas cores',
};

// "Cartas azuis e vermelhas" — the colors as adjectives for "cartas"
const COLOR_ADJECTIVES: Record<Exclude<ColorFilterValue, 'C'>, string> = {
  W: 'brancas',
  U: 'azuis',
  B: 'pretas',
  R: 'vermelhas',
  G: 'verdes',
};

function joinPt(words: string[]): string {
  return words.length <= 1
    ? (words[0] ?? '')
    : `${words.slice(0, -1).join(', ')} e ${words.at(-1)}`;
}

/**
 * Zé's tip under "Relação com as cores": what the marked colors will find with the chosen option,
 * e.g. "Cartas azuis, inclusive as que também têm outras cores."
 */
export function colorScopeHint(scope: ColorScope, colors: readonly ColorFilterValue[]): string {
  const colorless = colors.includes('C');
  const marked = colors.filter((c): c is Exclude<ColorFilterValue, 'C'> => c !== 'C');
  const deck = colorList(marked).toLowerCase(); // "azul e vermelho"
  switch (scope) {
    case 'colors':
      if (colorless) return 'Cartas incolores.';
      if (!marked.length) return 'Marque cores para ver as cartas que têm essas cores.';
      return `Cartas ${joinPt(marked.map((c) => COLOR_ADJECTIVES[c]))}, inclusive as que também têm outras cores.`;
    case 'identity_at_most':
      if (colorless) return 'Cartas de identidade incolor: cabem em qualquer deck de Commander.';
      if (!marked.length) return 'Marque as cores do seu comandante para ver o que cabe no deck.';
      return `Cartas que cabem num deck ${deck}: nenhuma cor fora dessas, incolores incluídas.`;
    case 'identity_exact':
      if (colorless) return 'Cartas de identidade incolor.';
      if (!marked.length) return 'Marque cores para ver as cartas com exatamente essa identidade.';
      return `Cartas com identidade exatamente ${deck}: nem mais, nem menos.`;
  }
}

/** The rarities with a checkbox (special and bonus are rare oddities and stay unfiltered). */
export const RARITY_OPTIONS: readonly Rarity[] = ['common', 'uncommon', 'rare', 'mythic'];

export const SORT_LABELS: Record<CardSort, string> = {
  relevance: 'Relevância',
  name: 'Nome',
  cmc: 'Valor de mana',
  price: 'Preço',
  released: 'Data de lançamento',
};

/** Shorter labels for the narrow mobile sort select (as in the mobile mockup). */
export const SORT_SHORT_LABELS: Record<CardSort, string> = {
  ...SORT_LABELS,
  released: 'Lançamento',
};

export const DEFAULT_PAGE_SIZE = 20;

export function emptyFilters(): SearchFilters {
  return {
    colors: [],
    colorScope: 'colors',
    type: '',
    cmcMin: null,
    cmcMax: null,
    rarities: [],
    format: null,
  };
}

export function emptyState(): SearchState {
  return { mode: 'name', query: '', filters: emptyFilters(), sort: null, page: 0 };
}

// ─── URL ↔ state ─────────────────────────────────────────

function single(value: LocationQuery[string] | undefined): string {
  const v = Array.isArray(value) ? value[0] : value;
  return typeof v === 'string' ? v.trim() : '';
}

function number(value: LocationQuery[string] | undefined): number | null {
  const raw = single(value);
  const n = raw === '' ? NaN : Number(raw);
  return Number.isFinite(n) && n >= 0 ? n : null;
}

const SORTS = Object.keys(SORT_LABELS) as CardSort[];
const FORMAT_KEY = /^[a-z0-9_]{1,30}$/;

/** Reads the state from the query string; anything malformed falls back to its default. */
export function fromQuery(query: LocationQuery): SearchState {
  const text = single(query.text);
  const name = single(query.q);
  const mode: SearchMode = text || single(query.mode) === 'oracle' ? 'oracle' : 'name';

  const colorLetters = Array.from(single(query.colors).toUpperCase());
  let colors = COLOR_OPTIONS.filter((c) => colorLetters.includes(c));
  if (colors.includes('C')) colors = ['C'];

  const ident = single(query.ident);
  const rarityValues = single(query.rarity).toLowerCase().split(',');
  const rarities = RARITY_OPTIONS.filter((r) => rarityValues.includes(r));
  const format = single(query.format).toLowerCase();
  const sort = single(query.sort).toLowerCase() as CardSort;
  const page = number(query.page);

  return {
    mode,
    query: mode === 'oracle' ? text : name,
    filters: {
      colors,
      colorScope:
        ident === 'at_most' ? 'identity_at_most' : ident === 'exact' ? 'identity_exact' : 'colors',
      type: single(query.type),
      cmcMin: number(query.cmcMin),
      cmcMax: number(query.cmcMax),
      rarities: rarities.length === RARITY_OPTIONS.length ? [] : rarities,
      format: FORMAT_KEY.test(format) ? format : null,
    },
    sort: SORTS.includes(sort) ? sort : null,
    page: page != null && Number.isInteger(page) && page >= 1 ? page - 1 : 0,
  };
}

/** Writes the state as a short query string: defaults are left out, the page is one-based. */
export function toQuery(state: SearchState): LocationQueryRaw {
  const { filters: f } = state;
  const query: LocationQueryRaw = {};
  const text = state.query.trim();
  if (state.mode === 'oracle') {
    if (text) query.text = text;
    else query.mode = 'oracle';
  } else if (text) {
    query.q = text;
  }
  if (f.colors.length) query.colors = f.colors.join('');
  if (f.colors.length && f.colorScope !== 'colors') {
    query.ident = f.colorScope === 'identity_exact' ? 'exact' : 'at_most';
  }
  if (f.type.trim()) query.type = f.type.trim();
  if (f.cmcMin != null) query.cmcMin = String(f.cmcMin);
  if (f.cmcMax != null) query.cmcMax = String(f.cmcMax);
  if (f.rarities.length) query.rarity = f.rarities.join(',');
  if (f.format) query.format = f.format;
  if (state.sort) query.sort = state.sort;
  if (state.page > 0) query.page = String(state.page + 1);
  return query;
}

// ─── state → API ─────────────────────────────────────────

/** Sort direction that reads naturally: most expensive / newest first, A→Z and cheapest first. */
function directionFor(sort: CardSort): 'asc' | 'desc' {
  return sort === 'price' || sort === 'released' ? 'desc' : 'asc';
}

/** Whether "Relevância" makes sense: it ranks by name similarity, so it needs a name query. */
export function canSortByRelevance(state: Pick<SearchState, 'mode' | 'query'>): boolean {
  return state.mode === 'name' && state.query.trim() !== '';
}

export function toSearchParams(state: SearchState, size = DEFAULT_PAGE_SIZE): SearchParams {
  const { filters: f } = state;
  const params: SearchParams = { page: state.page, size };
  const text = state.query.trim();
  if (text) {
    if (state.mode === 'oracle') params.text = text;
    else params.q = text;
  }
  if (f.colors.length) {
    if (f.colorScope === 'colors') {
      params.colors = f.colors;
    } else {
      params.identity = f.colors;
      params.identityMatch = f.colorScope === 'identity_exact' ? 'exact' : 'at_most';
    }
  }
  if (f.type.trim()) params.type = f.type.trim();
  if (f.cmcMin != null) params.cmcMin = f.cmcMin;
  if (f.cmcMax != null) params.cmcMax = f.cmcMax;
  if (f.rarities.length) params.rarity = f.rarities;
  if (f.format) params.format = f.format;
  const sort = state.sort === 'relevance' && !canSortByRelevance(state) ? null : state.sort;
  if (sort) {
    params.sort = sort;
    params.dir = directionFor(sort);
  }
  return params;
}

// ─── labels ──────────────────────────────────────────────

/** Chips describing what narrows the results, e.g. `Azul`, `CMC 0–5`, `Legal em Modern`. */
export function activeFilterLabels(state: SearchState): string[] {
  const { filters: f } = state;
  const labels: string[] = [];
  const text = state.query.trim();
  if (state.mode === 'oracle' && text) labels.push(`Oracle contém “${text}”`);
  if (f.colors.length) {
    const colors = colorList(f.colors);
    labels.push(
      f.colorScope === 'colors'
        ? colors
        : `Identidade ${f.colorScope === 'identity_exact' ? 'exatamente' : 'no máximo'} ${colors}`,
    );
  }
  if (f.type.trim()) labels.push(`Tipo “${f.type.trim()}”`);
  if (f.cmcMin != null && f.cmcMax != null) labels.push(`CMC ${f.cmcMin}–${f.cmcMax}`);
  else if (f.cmcMin != null) labels.push(`CMC ≥ ${f.cmcMin}`);
  else if (f.cmcMax != null) labels.push(`CMC ≤ ${f.cmcMax}`);
  if (f.rarities.length) labels.push(f.rarities.map((r) => RARITY_LABELS[r]).join(' ou '));
  if (f.format) labels.push(`Legal em ${formatLabel(f.format)}`);
  return labels;
}

/** How many filter groups are set (the badge on the mobile "Filtros" button). */
export function filterCount(f: SearchFilters): number {
  return [
    f.colors.length > 0,
    f.type.trim() !== '',
    f.cmcMin != null || f.cmcMax != null,
    f.rarities.length > 0,
    f.format != null,
  ].filter(Boolean).length;
}

/** Toggles a color button; C (colorless) and the colors exclude each other. */
export function toggleColor(
  colors: readonly ColorFilterValue[],
  color: ColorFilterValue,
): ColorFilterValue[] {
  if (colors.includes(color)) return colors.filter((c) => c !== color);
  if (color === 'C') return ['C'];
  return COLOR_OPTIONS.filter((c) => c !== 'C' && (c === color || colors.includes(c)));
}

/**
 * Toggles a rarity checkbox, where `[]` means all are checked; checking all goes back to `[]`.
 * The last checked box cannot be unchecked (no rarity at all would just empty the results).
 */
export function toggleRarity(rarities: readonly Rarity[], rarity: Rarity): Rarity[] {
  const checked = rarities.length ? rarities : RARITY_OPTIONS;
  const next = checked.includes(rarity)
    ? checked.filter((r) => r !== rarity)
    : RARITY_OPTIONS.filter((r) => r === rarity || checked.includes(r));
  if (next.length === 0) return [...rarities];
  return next.length === RARITY_OPTIONS.length ? [] : next;
}

export function isRarityChecked(rarities: readonly Rarity[], rarity: Rarity): boolean {
  return rarities.length === 0 || rarities.includes(rarity);
}
