import type { LocationQuery, LocationQueryRaw } from 'vue-router';
import type { CardSort, ColorFilterValue, Rarity, SearchParams, SortDirection } from '@/types/api';
import { RARITY_LABELS, colorList, formatLabel } from './format';

/**
 * The search screen's state, kept in the route's query string (arquitetura §5.2) so a search can be
 * shared by link and the back button restores it. This module converts between that state, the URL
 * and the API parameters; it has no Vue or network code.
 */

/** Which field the search box searches (the mockup's "Nome da carta" / "Texto da carta" toggle). */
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
  /** `null` = the sort's natural direction (see {@link naturalDirection}). */
  dir: SortDirection | null;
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
 * The tip under "Relação com as cores": what the marked colors will find with the chosen option,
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
  return { mode: 'name', query: '', filters: emptyFilters(), sort: null, dir: null, page: 0 };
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
  const dir = single(query.dir).toLowerCase();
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
    dir: dir === 'asc' || dir === 'desc' ? dir : null,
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
  if (state.dir) query.dir = state.dir;
  if (state.page > 0) query.page = String(state.page + 1);
  return query;
}

// ─── sort ────────────────────────────────────────────────

/** Sort direction that reads naturally: most expensive / newest first, A→Z and lowest CMC first. */
export function naturalDirection(sort: CardSort): SortDirection {
  return sort === 'price' || sort === 'released' ? 'desc' : 'asc';
}

/** Whether "Relevância" makes sense: it ranks by name similarity, so it needs a name query. */
export function canSortByRelevance(state: Pick<SearchState, 'mode' | 'query'>): boolean {
  return state.mode === 'name' && state.query.trim() !== '';
}

/** The sorts offered for this search: "Relevância" only with a name query. */
export function sortOptions(state: Pick<SearchState, 'mode' | 'query'>): CardSort[] {
  return SORTS.filter((s) => s !== 'relevance' || canSortByRelevance(state));
}

/** The sort in effect: the chosen one if it applies, else the API default. */
export function effectiveSort(state: Pick<SearchState, 'mode' | 'query' | 'sort'>): CardSort {
  if (state.sort && (state.sort !== 'relevance' || canSortByRelevance(state))) return state.sort;
  return canSortByRelevance(state) ? 'relevance' : 'name';
}

/** Relevance always puts the closest names first; every other sort can be flipped. */
export function canFlipDirection(sort: CardSort): boolean {
  return sort !== 'relevance';
}

/** The direction in effect for the current sort. */
export function sortDirection(state: Pick<SearchState, 'mode' | 'query' | 'sort' | 'dir'>) {
  return state.dir ?? naturalDirection(effectiveSort(state));
}

/**
 * The state change for picking a sort: the default one is left out of the URL, and the direction
 * goes back to the new sort's natural one.
 */
export function withSort(
  state: Pick<SearchState, 'mode' | 'query'>,
  sort: CardSort,
): Pick<SearchState, 'sort' | 'dir'> {
  return { sort: sort === effectiveSort({ ...state, sort: null }) ? null : sort, dir: null };
}

/** The state change for picking a direction: the natural one is left out of the URL. */
export function withDirection(
  state: Pick<SearchState, 'mode' | 'query' | 'sort'>,
  dir: SortDirection,
): Pick<SearchState, 'dir'> {
  return { dir: dir === naturalDirection(effectiveSort(state)) ? null : dir };
}

// ─── state → API ─────────────────────────────────────────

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
  // Left to the API default unless something was picked; relevance has no direction
  const sort = effectiveSort(state);
  const picked = state.sort === sort; // a relevance pick without a name query falls back
  if ((picked || state.dir) && canFlipDirection(sort)) {
    params.sort = sort;
    params.dir = sortDirection(state);
  } else if (picked) {
    params.sort = sort;
  }
  return params;
}

// ─── labels ──────────────────────────────────────────────

export type ChipKey = 'text' | 'colors' | 'type' | 'cmc' | 'rarity' | 'format';

export interface FilterChip {
  key: ChipKey;
  /** E.g. `Azul`, `CMC 0–5`, `Legal em Modern`. */
  label: string;
  /** Accessible name of the chip's × button. */
  removeLabel: string;
  /** The marked colors, drawn as dots before the label. */
  colors?: ColorFilterValue[];
}

/** Chips describing what narrows the results, in the mockup's words; each one can be removed. */
export function activeFilterChips(state: SearchState): FilterChip[] {
  const { filters: f } = state;
  const chips: FilterChip[] = [];
  const text = state.query.trim();
  if (state.mode === 'oracle' && text) {
    chips.push({
      key: 'text',
      label: `Texto contém “${text}”`,
      removeLabel: 'Remover busca no texto',
    });
  }
  if (f.colors.length) {
    const colors = colorList(f.colors);
    const label =
      f.colorScope === 'colors'
        ? colors
        : `Identidade ${f.colorScope === 'identity_exact' ? 'exatamente' : 'no máximo'} ${colors}`;
    chips.push({ key: 'colors', label, removeLabel: `Remover filtro ${label}`, colors: f.colors });
  }
  if (f.type.trim()) {
    chips.push({
      key: 'type',
      label: `Tipo “${f.type.trim()}”`,
      removeLabel: 'Remover filtro de tipo',
    });
  }
  const cmc =
    f.cmcMin != null && f.cmcMax != null
      ? `CMC ${f.cmcMin}–${f.cmcMax}`
      : f.cmcMin != null
        ? `CMC ≥ ${f.cmcMin}`
        : f.cmcMax != null
          ? `CMC ≤ ${f.cmcMax}`
          : null;
  if (cmc) chips.push({ key: 'cmc', label: cmc, removeLabel: 'Remover filtro de CMC' });
  if (f.rarities.length) {
    chips.push({
      key: 'rarity',
      label: f.rarities.map((r) => RARITY_LABELS[r]).join(' ou '),
      removeLabel: 'Remover filtro de raridade',
    });
  }
  if (f.format) {
    chips.push({
      key: 'format',
      label: `Legal em ${formatLabel(f.format)}`,
      removeLabel: 'Remover filtro de formato',
    });
  }
  return chips;
}

/** The state change for a chip's ×: that filter goes back to its default. */
export function removeChip(state: SearchState, key: ChipKey): Partial<SearchState> {
  const f = state.filters;
  switch (key) {
    case 'text':
      return { query: '' };
    case 'colors':
      return { filters: { ...f, colors: [], colorScope: 'colors' } };
    case 'type':
      return { filters: { ...f, type: '' } };
    case 'cmc':
      return { filters: { ...f, cmcMin: null, cmcMax: null } };
    case 'rarity':
      return { filters: { ...f, rarities: [] } };
    case 'format':
      return { filters: { ...f, format: null } };
  }
}

/** "6 cartas encontradas" — the count above the results. */
export function resultCountLabel(n: number): string {
  if (n === 0) return 'Nenhuma carta encontrada';
  if (n === 1) return '1 carta encontrada';
  return `${n.toLocaleString('pt-BR')} cartas encontradas`;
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

/**
 * The home page (mockup "Início"): nothing typed, filtered or sorted yet. The mode can be picked
 * there without leaving it.
 */
export function isHome(state: Pick<SearchState, 'query' | 'filters' | 'sort'>): boolean {
  return !state.query.trim() && filterCount(state.filters) === 0 && state.sort == null;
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

// ─── loading and empty states ────────────────────────────

/** What is being looked for, under "Procurando…": `Cartas com “draw a card” no texto`. */
export function searchSummary(state: Pick<SearchState, 'mode' | 'query' | 'filters'>): string {
  const text = state.query.trim();
  if (text) return `Cartas com “${text}” ${state.mode === 'oracle' ? 'no texto' : 'no nome'}`;
  return filterCount(state.filters) ? 'Cartas com esses filtros' : 'Todas as cartas';
}

export interface EmptyResult {
  text: string;
  /** The other search mode worth a try with the same words, if any. */
  switchTo: SearchMode | null;
}

/** The explanation when nothing was found, by mode (mockup "Sem resultado"). */
export function emptyResult(state: Pick<SearchState, 'mode' | 'query' | 'filters'>): EmptyResult {
  const text = state.query.trim();
  const filtered = filterCount(state.filters) > 0;
  const andFilters = filtered ? ' Os filtros também podem estar escondendo cartas.' : '';
  if (text && state.mode === 'name') {
    return {
      text: `Nenhuma carta com o nome “${text}”. Confira a grafia, tente só uma parte do nome ou procure no texto das cartas.${andFilters}`,
      switchTo: 'oracle',
    };
  }
  if (text) {
    return {
      text: `Nenhuma carta com “${text}” no texto. Confira a grafia, use menos palavras ou procure pelo nome.${andFilters}`,
      switchTo: 'name',
    };
  }
  return { text: 'Nenhuma carta com esses filtros. Tente afrouxar algum deles.', switchTo: null };
}

// ─── advanced search from the card detail (proposal 012) ─

/**
 * Where the card detail's "Busca avançada" starts: the filters and sort of the search the card was
 * opened from (`previous`), or nothing; always by name, with [typed] (the header field) as the words.
 */
export function advancedSearchStart(previous: SearchState | null, typed: string): SearchState {
  return {
    ...emptyState(),
    ...(previous && { filters: previous.filters, sort: previous.sort, dir: previous.dir }),
    query: typed.trim(),
  };
}

/**
 * The search "Ver cartas" / "Ver N resultados" opens. With nothing typed, marked or sorted it lists
 * the whole catalog by name, as "Ver cartas" on the home page does, instead of landing on the home page.
 */
export function advancedSearch(
  start: SearchState,
  patch: Partial<Pick<SearchState, 'filters' | 'sort' | 'dir'>>,
): SearchState {
  const next = { ...start, ...patch, page: 0 };
  return isHome(next) ? { ...next, sort: 'name' } : next;
}
