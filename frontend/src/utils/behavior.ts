import type { SearchState } from './search-state';
import type { UsageEventName, UsageProps, UsageValue } from './usage-events';

/**
 * Behaviour events (proposal 008), summed up here before they leave: the server never sees two
 * actions of the same person linked together. Pure functions and a small state machine; the pages
 * call them and `services/api/usage.ts` sends the result.
 */

type Track = <N extends UsageEventName>(name: N, props?: UsageProps<N>) => void;

export type SearchKind = 'name' | 'text' | 'browse';

/** A search "refined" is another one within this long without opening a card. */
export const REFINE_WINDOW_MS = 60_000;

export function searchKind(state: Pick<SearchState, 'mode' | 'query'>): SearchKind {
  if (state.query.trim() === '') return 'browse';
  return state.mode === 'oracle' ? 'text' : 'name';
}

/** Position of an opened result: 1, 2-5, 6-20, or anywhere past the first page. */
export function resultPosition(
  index: number,
  page: number,
): UsageValue<'search_outcome', 'position'> {
  if (page > 0) return 'next_page';
  if (index === 0) return '1';
  return index < 5 ? '2-5' : '6-20';
}

export function suggestionPosition(
  index: number,
): UsageValue<'search_entry', 'suggestion_position'> {
  if (index === 0) return '1';
  return index < 3 ? '2-3' : '4-10';
}

export function duration(ms: number): UsageValue<'search_time', 'duration'> {
  if (ms < 500) return '<0.5s';
  return ms <= 2000 ? '0.5-2s' : '>2s';
}

export function device(width: number): UsageValue<'client', 'device'> {
  if (width < 600) return 'phone';
  return width < 1024 ? 'tablet' : 'desktop';
}

/** The filters of a search, by the names of the closed list (the sort only when chosen). */
export function activeFilters(state: SearchState): UsageValue<'filter_used', 'filter'>[] {
  const f = state.filters;
  const used: UsageValue<'filter_used', 'filter'>[] = [];
  if (f.colors.length) used.push('color');
  if (f.colors.length && f.colorScope !== 'colors') used.push('color_scope');
  if (f.type.trim()) used.push('type');
  if (f.cmcMin != null || f.cmcMax != null) used.push('cmc');
  if (f.rarities.length) used.push('rarity');
  if (f.format) used.push('format');
  if (state.sort) used.push('sort');
  return used;
}

/** Which API call failed, from its URL; null for the ones not measured. */
export function apiEndpoint(url: string): UsageValue<'api_error', 'endpoint'> | null {
  const path = url.split('?')[0] ?? '';
  if (path.endsWith('/cards/search')) return 'search';
  if (path.endsWith('/cards/autocomplete')) return 'autocomplete';
  if (/\/cards\/[^/]+$/.test(path)) return 'detail';
  if (/\/cards\/[^/]+\/printings$/.test(path)) return 'printings';
  if (/\/cards\/[^/]+\/tournaments$/.test(path)) return 'tournaments';
  if (/\/decks\/[^/]+$/.test(path)) return 'deck';
  if (path.endsWith('/feedback')) return 'feedback';
  return null;
}

export function errorKind(
  status: number | null,
  timedOut: boolean,
): UsageValue<'api_error', 'kind'> {
  if (status === null) return timedOut ? 'timeout' : 'network';
  return status >= 500 ? '5xx' : '4xx';
}

/**
 * Follows the current search until it ends, and reports how: a card opened from its results
 * (`clicked`, with the position), another search within a minute without opening one (`refined`), or
 * the page left / a search after more than a minute (`abandoned`). One outcome per search.
 */
export function createSearchTracker(track: Track, now: () => number) {
  let current: { kind: SearchKind; at: number } | null = null;

  function end(outcome: 'refined' | 'abandoned') {
    if (current) track('search_outcome', { outcome, mode: current.kind });
    current = null;
  }

  return {
    /** A new search was shown (new words or mode; not a filter, sort or page change). */
    started(kind: SearchKind) {
      if (current) end(now() - current.at <= REFINE_WINDOW_MS ? 'refined' : 'abandoned');
      current = { kind, at: now() };
    },

    /** A result was opened; only the first one of a search counts. */
    opened(index: number, page: number) {
      if (!current) return;
      track('search_outcome', {
        outcome: 'clicked',
        position: resultPosition(index, page),
        mode: current.kind,
      });
      current = null;
    },

    /** A suggestion was picked: the search before it, if not opened, was refined. */
    pickedSuggestion() {
      if (current) end('refined');
    },

    /** The page was hidden or closed. */
    left() {
      end('abandoned');
    },
  };
}
