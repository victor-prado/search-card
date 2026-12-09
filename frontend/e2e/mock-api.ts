import type { Page, Route } from '@playwright/test';
import autocomplete from './fixtures/autocomplete-lightning.json' with { type: 'json' };
import searchPage from './fixtures/search-lightning.json' with { type: 'json' };
import akki from './fixtures/card-akki-lavarunner.json' with { type: 'json' };
import bonecrusher from './fixtures/card-bonecrusher-giant.json' with { type: 'json' };
import delver from './fixtures/card-delver-of-secrets.json' with { type: 'json' };
import fireIce from './fixtures/card-fire-ice.json' with { type: 'json' };
import bolt from './fixtures/card-lightning-bolt.json' with { type: 'json' };
import whoWhat from './fixtures/card-who-what.json' with { type: 'json' };
import akkiPrintings from './fixtures/printings-akki-lavarunner.json' with { type: 'json' };
import bonecrusherPrintings from './fixtures/printings-bonecrusher-giant.json' with { type: 'json' };
import delverPrintings from './fixtures/printings-delver-of-secrets.json' with { type: 'json' };
import fireIcePrintings from './fixtures/printings-fire-ice.json' with { type: 'json' };
import boltPrintings from './fixtures/printings-lightning-bolt.json' with { type: 'json' };
import whoWhatPrintings from './fixtures/printings-who-what.json' with { type: 'json' };
import boltTournaments from './fixtures/tournaments-lightning-bolt.json' with { type: 'json' };
import leagueDeck from './fixtures/deck-league.json' with { type: 'json' };
import challengeDeck from './fixtures/deck-challenge.json' with { type: 'json' };
import kinnan from './fixtures/card-kinnan-bonder-prodigy.json' with { type: 'json' };
import kinnanPrintings from './fixtures/printings-kinnan-bonder-prodigy.json' with { type: 'json' };
import kinnanTournaments from './fixtures/tournaments-kinnan.json' with { type: 'json' };
import cedhDeck from './fixtures/deck-cedh.json' with { type: 'json' };

/**
 * Fake backend for the E2E tests: answers every `/api/...` call in the browser from fixtures captured
 * from the real API (full catalog), so the tests need neither the backend nor the database and never
 * call Scryfall. Card images become a 1×1 PNG.
 */
export const CARDS = { akki, bonecrusher, delver, fireIce, bolt, whoWhat, kinnan };

/** Every paper printing of each card (proposal 015), captured from the real API with them. */
export const PRINTINGS = {
  akki: akkiPrintings,
  bonecrusher: bonecrusherPrintings,
  delver: delverPrintings,
  fireIce: fireIcePrintings,
  bolt: boltPrintings,
  whoWhat: whoWhatPrintings,
  kinnan: kinnanPrintings,
};

const printingsById = new Map<string, unknown[]>(
  (Object.keys(CARDS) as Array<keyof typeof CARDS>).map((k) => [CARDS[k].id, PRINTINGS[k]]),
);

/**
 * A card with mana symbols in its text, its Portuguese text and a ruling (proposal 011). Not captured:
 * no fixture has them, so it is the captured Lightning Bolt with Sol Ring's Oracle text and made-up
 * Portuguese text and ruling, covering a hybrid, energy (drawn without the pip) and a symbol
 * mana-font lacks.
 */
export const SYMBOLS_CARD = {
  ...bolt,
  id: '5011a1b0-0000-4000-8000-000000000011',
  printingsCount: 0,
  name: 'Sol Ring',
  manaCost: '{1}',
  typeLine: 'Artifact',
  oracleText: '{T}: Add {C}{C}.',
  translations: {
    pt: {
      ...bolt.translations.pt,
      printedName: 'Anel Solar',
      printedTypeLine: 'Artefato',
      printedText: '{T}: Adicione {C}{C}.',
    },
  },
  rulings: [
    {
      publishedAt: '2021-03-19',
      comment: 'You may pay {2/W} with {2} or {W}, then get {E}. {W/U/R} is not a real symbol.',
    },
  ],
};

/**
 * Tournament decks (proposta 016), captured from the API after a real Magic Online sync: Lightning Bolt's section
 * and two decks with it, a Pauper League (the first of the section) and a Pauper Challenge. The local database had
 * no dollar rate, so the prices in reais were filled at a fixed R$ 5,04. Every other card was not played.
 *
 * Commander (proposta 017), captured the same way after a real TopDeck.gg sync: Kinnan, Bonder Prodigy (only cEDH,
 * commander of some decks and in the 99 of others) and the first deck of its section, where it is the commander.
 * That database had no printings yet, so Kinnan has none here.
 */
export const TOURNAMENTS = { bolt: boltTournaments, kinnan: kinnanTournaments };
export const DECKS = { league: leagueDeck, challenge: challengeDeck, cedh: cedhDeck };
const decksById = new Map<string, unknown>(Object.values(DECKS).map((d) => [String(d.id), d]));

const byId = new Map<string, unknown>(
  [...Object.values(CARDS), SYMBOLS_CARD].map((c) => [c.id, c]),
);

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
  /** How many times the page asked for a card's printings. */
  printingRequests: number;
  /** Printings answer 500 while set. */
  failPrintings: boolean;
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
    printingRequests: 0,
    failPrintings: false,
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
      const [, printingsOf] = path.match(/^\/cards\/([^/]+)\/printings$/) ?? [];
      if (printingsOf && byId.has(printingsOf)) {
        api.printingRequests++;
        if (api.failPrintings) {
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
        return json(route, printingsById.get(printingsOf) ?? []);
      }
      const [, tournamentsOf] = path.match(/^\/cards\/([^/]+)\/tournaments$/) ?? [];
      if (tournamentsOf && byId.has(tournamentsOf)) {
        if (tournamentsOf === bolt.id) return json(route, boltTournaments);
        if (tournamentsOf === kinnan.id) return json(route, kinnanTournaments);
        return json(route, { since: boltTournaments.since, formats: [], decks: [] });
      }
      const [, deckId] = path.match(/^\/decks\/([^/]+)$/) ?? [];
      if (deckId && decksById.has(deckId)) return json(route, decksById.get(deckId));
      const [, id] = path.match(/^\/cards\/([^/]+)$/) ?? [];
      if (id && byId.has(id)) return json(route, byId.get(id));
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
