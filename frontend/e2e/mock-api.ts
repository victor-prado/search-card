import type { Page, Route } from '@playwright/test';
import autocomplete from './fixtures/autocomplete-lightning.json' with { type: 'json' };
import searchPage from './fixtures/search-lightning.json' with { type: 'json' };
import akki from './fixtures/card-akki-lavarunner.json' with { type: 'json' };
import bonecrusher from './fixtures/card-bonecrusher-giant.json' with { type: 'json' };
import delver from './fixtures/card-delver-of-secrets.json' with { type: 'json' };
import fireIce from './fixtures/card-fire-ice.json' with { type: 'json' };
import bolt from './fixtures/card-lightning-bolt.json' with { type: 'json' };
import whoWhat from './fixtures/card-who-what.json' with { type: 'json' };

/**
 * Fake backend for the E2E tests: answers every `/api/...` call in the browser from fixtures captured
 * from the real API (full catalog), so the tests need neither the backend nor the database and never
 * call Scryfall. Card images become a 1×1 PNG.
 */
export const CARDS = { akki, bonecrusher, delver, fireIce, bolt, whoWhat };

const byId = new Map<string, unknown>(Object.values(CARDS).map((c) => [c.id, c]));

// The app (localhost:9100) and the API base URL (localhost:8080) are different origins
const CORS = { 'access-control-allow-origin': '*' };

const PIXEL = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=',
  'base64',
);

export interface MockApi {
  /** Query params of each search request the page made, in order. */
  searches: URLSearchParams[];
  /** Milliseconds each search waits before answering (to see the loading state). */
  searchDelay: number;
  /** Searches answer 500 while set. */
  failSearches: boolean;
  /** Bodies of each feedback the page sent, in order. */
  feedbacks: unknown[];
  /** Status of the next feedback answers (201 = stored). */
  feedbackStatus: number;
  /** Milliseconds each feedback waits before answering. */
  feedbackDelay: number;
  /** Names GET /api/thanks answers; `null` makes it answer 500. */
  thanks: string[] | null;
  /** Bodies of each usage report the page sent (POST /api/usage), in order. */
  usage: { visit?: unknown; events?: { name: string; props?: Record<string, string> }[] }[];
}

export async function mockApi(page: Page): Promise<MockApi> {
  const api: MockApi = {
    searches: [],
    searchDelay: 0,
    failSearches: false,
    feedbacks: [],
    feedbackStatus: 201,
    feedbackDelay: 0,
    thanks: [],
    usage: [],
  };

  await page.route('https://cards.scryfall.io/**', (route) =>
    route.fulfill({ contentType: 'image/png', body: PIXEL }),
  );

  // Only the API: the dev server also serves modules under /src/services/api/
  await page.route(
    (url) => url.pathname.startsWith('/api/'),
    async (route) => {
      const url = new URL(route.request().url());
      const params = url.searchParams;
      const path = url.pathname.slice('/api'.length);

      if (path === '/feedback') {
        if (route.request().method() === 'OPTIONS') {
          return route.fulfill({
            status: 204,
            headers: {
              ...CORS,
              'access-control-allow-methods': 'POST,OPTIONS',
              'access-control-allow-headers': 'content-type',
            },
          });
        }
        api.feedbacks.push(route.request().postDataJSON());
        if (api.feedbackDelay) await new Promise((r) => setTimeout(r, api.feedbackDelay));
        if (api.feedbackStatus === 201) return route.fulfill({ status: 201, headers: CORS });
        return route.fulfill({
          status: api.feedbackStatus,
          headers: { ...CORS, 'retry-after': '3600' },
          contentType: 'application/problem+json',
          body: JSON.stringify({ type: 'about:blank', status: api.feedbackStatus }),
        });
      }
      if (path === '/usage') {
        // text/plain JSON, like the real app sends it (no CORS preflight)
        api.usage.push(JSON.parse(route.request().postData() ?? '{}'));
        return route.fulfill({ status: 204, headers: CORS });
      }
      if (path === '/thanks') {
        if (api.thanks) return json(route, api.thanks);
        return route.fulfill({
          status: 500,
          headers: CORS,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            type: 'about:blank',
            title: 'Internal Server Error',
            status: 500,
          }),
        });
      }
      if (path === '/cards/autocomplete') {
        // Like the backend's prefix match: the English name, or the Portuguese one without accents
        const q = fold(params.get('q') ?? '');
        return json(
          route,
          autocomplete.flatMap((s) => {
            if (fold(s.name).startsWith(q)) return [s];
            if (s.printedName && fold(s.printedName).startsWith(q)) {
              return [{ ...s, matchedLang: 'pt' }];
            }
            return [];
          }),
        );
      }
      if (path === '/cards/search') {
        api.searches.push(params);
        if (api.searchDelay) await new Promise((r) => setTimeout(r, api.searchDelay));
        if (api.failSearches) {
          return route.fulfill({
            status: 500,
            headers: CORS,
            contentType: 'application/problem+json',
            body: JSON.stringify({
              type: 'about:blank',
              title: 'Internal Server Error',
              status: 500,
            }),
          });
        }
        return json(route, search(params));
      }
      const [, id, prices] = path.match(/^\/cards\/([^/]+)(\/prices)?$/) ?? [];
      if (id && byId.has(id)) {
        return json(route, prices ? priceTrend(Number(params.get('days') ?? 90)) : byId.get(id));
      }
      return route.fulfill({
        status: 404,
        headers: CORS,
        contentType: 'application/problem+json',
        body: JSON.stringify({ type: 'about:blank', title: 'Not Found', status: 404 }),
      });
    },
  );

  return api;
}

/** Lowercase without accents, as the backend compares Portuguese names. */
function fold(text: string) {
  return text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
}

function json(route: Route, body: unknown) {
  return route.fulfill({
    headers: CORS,
    contentType: 'application/json',
    body: JSON.stringify(body),
  });
}

/** The captured "lightning" page; a color filter keeps only the cards with those colors. */
function search(params: URLSearchParams) {
  // "xyzzy" finds nothing, by name or in the text
  if (`${params.get('q')} ${params.get('text')}`.includes('xyzzy')) {
    return { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
  }
  const colors = params.getAll('colors');
  const content = searchPage.content.filter((c) =>
    colors.every((color) => c.colors?.includes(color)),
  );
  if (colors.length === 0) return { ...searchPage, page: Number(params.get('page') ?? 0) };
  return { content, page: 0, size: 20, totalElements: content.length, totalPages: 1 };
}

/** One point a day up to today (UTC), a gentle wave around US$ 1.40, in reais at R$ 5.0383. */
function priceTrend(days: number) {
  const today = Date.UTC(
    new Date().getUTCFullYear(),
    new Date().getUTCMonth(),
    new Date().getUTCDate(),
  );
  return Array.from({ length: days }, (_, i) => ({
    date: new Date(today - (days - 1 - i) * 86_400_000).toISOString().slice(0, 10),
    priceUsd: Math.round((1.4 + 0.3 * Math.sin(i / 7)) * 100) / 100,
  })).map((p) => ({ ...p, priceBrl: Math.round(p.priceUsd * 5.0383 * 100) / 100 }));
}
