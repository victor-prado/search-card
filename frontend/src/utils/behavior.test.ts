import { describe, expect, it } from 'vitest';
import {
  activeFilters,
  apiEndpoint,
  createSearchTracker,
  device,
  duration,
  errorKind,
  resultPosition,
  searchKind,
  suggestionPosition,
} from './behavior';
import { emptyState } from './search-state';

describe('buckets', () => {
  it('positions, durations and devices', () => {
    expect([0, 1, 4, 5, 19].map((i) => resultPosition(i, 0))).toEqual([
      '1',
      '2-5',
      '2-5',
      '6-20',
      '6-20',
    ]);
    expect(resultPosition(0, 1)).toBe('next_page');
    expect([0, 1, 2, 3, 9].map(suggestionPosition)).toEqual(['1', '2-3', '2-3', '4-10', '4-10']);
    expect([120, 500, 2000, 2001].map(duration)).toEqual(['<0.5s', '0.5-2s', '0.5-2s', '>2s']);
    expect([390, 600, 1023, 1440].map(device)).toEqual(['phone', 'tablet', 'tablet', 'desktop']);
  });

  it('search kinds', () => {
    expect(searchKind({ mode: 'name', query: '  ' })).toBe('browse');
    expect(searchKind({ mode: 'name', query: 'bolt' })).toBe('name');
    expect(searchKind({ mode: 'oracle', query: 'draw' })).toBe('text');
  });

  it('active filters, by their names in the closed list', () => {
    const state = emptyState();
    expect(activeFilters(state)).toEqual([]);
    state.filters = {
      colors: ['U'],
      colorScope: 'identity_at_most',
      type: 'goblin',
      cmcMin: null,
      cmcMax: 3,
      rarities: ['rare'],
      format: 'commander',
    };
    state.sort = 'price';
    expect(activeFilters(state)).toEqual([
      'color',
      'color_scope',
      'type',
      'cmc',
      'rarity',
      'format',
      'sort',
    ]);
  });

  it('api endpoints and error kinds', () => {
    const base = 'https://api.example/api';
    expect(apiEndpoint(`${base}/cards/search?q=bolt`)).toBe('search');
    expect(apiEndpoint('/cards/autocomplete')).toBe('autocomplete');
    expect(apiEndpoint('/cards/abc-123')).toBe('detail');
    expect(apiEndpoint('/cards/abc-123/printings')).toBe('printings');
    expect(apiEndpoint('/cards/abc-123/tournaments')).toBe('tournaments');
    expect(apiEndpoint('/decks/42')).toBe('deck');
    expect(apiEndpoint('/feedback')).toBe('feedback');
    expect(apiEndpoint('/thanks')).toBeNull();
    expect([
      errorKind(null, false),
      errorKind(null, true),
      errorKind(404, false),
      errorKind(503, false),
    ]).toEqual(['network', 'timeout', '4xx', '5xx']);
  });
});

describe('createSearchTracker', () => {
  function setup() {
    const events: unknown[] = [];
    let clock = 0;
    const tracker = createSearchTracker(
      (name, props) => events.push({ name, ...props }),
      () => clock,
    );
    return { tracker, events, advance: (ms: number) => (clock += ms) };
  }

  it('a search that ends in a click, at its position, once', () => {
    const { tracker, events } = setup();
    tracker.started('name');
    tracker.opened(2, 0);
    tracker.opened(0, 0);
    tracker.left();
    expect(events).toEqual([
      { name: 'search_outcome', outcome: 'clicked', position: '2-5', mode: 'name' },
    ]);
  });

  it('another search within a minute refines; after a minute, the first was abandoned', () => {
    const { tracker, events, advance } = setup();
    tracker.started('name');
    advance(30_000);
    tracker.started('text');
    advance(61_000);
    tracker.started('browse');
    tracker.left();
    expect(events).toEqual([
      { name: 'search_outcome', outcome: 'refined', mode: 'name' },
      { name: 'search_outcome', outcome: 'abandoned', mode: 'text' },
      { name: 'search_outcome', outcome: 'abandoned', mode: 'browse' },
    ]);
  });

  it('a picked suggestion refines the search before it, and leaves nothing open', () => {
    const { tracker, events } = setup();
    tracker.started('browse');
    tracker.pickedSuggestion();
    tracker.left();
    tracker.opened(0, 0);
    expect(events).toEqual([{ name: 'search_outcome', outcome: 'refined', mode: 'browse' }]);
  });
});
