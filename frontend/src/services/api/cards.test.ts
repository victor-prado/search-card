import {
  AxiosError,
  CanceledError,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios';
import { describe, expect, it } from 'vitest';
import { createCardApi } from './cards';
import { ApiError, createHttp, isCanceled } from './http';

type Reply = { status: number; data: unknown } | { network: true };

/** Client whose requests never leave the process: each one is recorded and answered with `reply`. */
function fakeApi(reply: Reply = { status: 200, data: [] }) {
  const http = createHttp('http://api.test/api');
  const urls: string[] = [];
  http.defaults.adapter = (config: InternalAxiosRequestConfig) => {
    urls.push(decodeURIComponent(http.getUri(config)));
    if ('network' in reply) {
      return Promise.reject(new AxiosError('Network Error', AxiosError.ERR_NETWORK, config));
    }
    const response: AxiosResponse = {
      data: reply.data,
      status: reply.status,
      statusText: '',
      headers: {},
      config,
    };
    if (reply.status >= 400) {
      return Promise.reject(
        new AxiosError('fail', AxiosError.ERR_BAD_REQUEST, config, null, response),
      );
    }
    return Promise.resolve(response);
  };
  return { api: createCardApi(http), urls };
}

describe('cardApi', () => {
  it('serializes search filters the way Spring binds them', async () => {
    const { api, urls } = fakeApi({ status: 200, data: { content: [] } });

    await api.search({
      q: 'bolt',
      text: '"draw a card"',
      colors: ['U', 'R'],
      colorMatch: 'exact',
      rarity: ['rare', 'mythic'],
      cmcMin: 0,
      format: 'commander',
      sort: 'price',
      dir: 'desc',
      page: 2,
    });

    expect(urls[0]).toBe(
      'http://api.test/api/cards/search?q=bolt&text="draw+a+card"&colors=U&colors=R&colorMatch=exact' +
        '&rarity=rare&rarity=mythic&cmcMin=0&format=commander&sort=price&dir=desc&page=2',
    );
  });

  it('leaves unset filters out of the URL', async () => {
    const { api, urls } = fakeApi({ status: 200, data: { content: [] } });

    await api.search({ q: '  ', text: '', colors: [], size: 1 });

    expect(urls[0]).toBe('http://api.test/api/cards/search?size=1');
  });

  it('returns the response body', async () => {
    const page = {
      content: [{ id: 'a', name: 'Lightning Bolt' }],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    };
    const { api } = fakeApi({ status: 200, data: page });

    await expect(api.search({ q: 'bolt' })).resolves.toEqual(page);
  });

  it('builds the autocomplete, detail and price URLs', async () => {
    const { api, urls } = fakeApi();

    await api.autocomplete('light', 5);
    await api.getCard('a/b');
    await api.getPriceTrend('abc', 30);
    await api.getPriceTrend('abc');

    expect(urls).toEqual([
      'http://api.test/api/cards/autocomplete?q=light&limit=5',
      'http://api.test/api/cards/a/b',
      'http://api.test/api/cards/abc/prices?days=30',
      'http://api.test/api/cards/abc/prices',
    ]);
  });

  it('escapes the card id in the path', async () => {
    const http = createHttp('http://api.test/api');
    let url = '';
    http.defaults.adapter = (config) => {
      url = http.getUri(config);
      return Promise.resolve({ data: {}, status: 200, statusText: '', headers: {}, config });
    };

    await createCardApi(http).getCard('a/b?c');

    expect(url).toBe('http://api.test/api/cards/a%2Fb%3Fc');
  });

  it('turns a problem+json 404 into an ApiError', async () => {
    const { api } = fakeApi({
      status: 404,
      data: { title: 'Not Found', status: 404, detail: "Card 'x' not found" },
    });

    const error = await api.getCard('x').catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 404, isNotFound: true, message: "Card 'x' not found" });
  });

  it('keeps the 400 detail, which says what to fix', async () => {
    const { api } = fakeApi({
      status: 400,
      data: { status: 400, detail: 'cmcMin must not be greater than cmcMax' },
    });

    await expect(api.search({ cmcMin: 5, cmcMax: 1 })).rejects.toMatchObject({
      status: 400,
      detail: 'cmcMin must not be greater than cmcMax',
    });
  });

  it('reports a 500 without a body', async () => {
    const { api } = fakeApi({ status: 500, data: '' });

    await expect(api.getPriceTrend('x')).rejects.toMatchObject({
      status: 500,
      problem: null,
      message: 'HTTP 500',
    });
  });

  it('reports an unreachable backend with a null status', async () => {
    const { api } = fakeApi({ network: true });

    await expect(api.autocomplete('bolt')).rejects.toMatchObject({
      status: null,
      message: 'Network error',
    });
  });

  it('lets canceled requests through as cancellations', async () => {
    const { api, urls } = fakeApi();
    const controller = new AbortController();
    controller.abort();

    const error = await api
      .autocomplete('bolt', undefined, { signal: controller.signal })
      .catch((e: unknown) => e);

    expect(error).toBeInstanceOf(CanceledError);
    expect(isCanceled(error)).toBe(true);
    expect(urls).toEqual([]);
  });
});
