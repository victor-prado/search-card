import type { AxiosInstance, AxiosRequestConfig } from 'axios';
import { http } from './http';
import type {
  CardDetail,
  CardSuggestion,
  CardSummary,
  Page,
  PricePoint,
  SearchParams,
} from '@/types/api';

/** Per-call options; `signal` aborts the request (e.g. when a newer autocomplete query starts). */
export type RequestOptions = Pick<AxiosRequestConfig, 'signal'>;

/** Drops unset filters (`undefined`, `null`, blank strings, empty lists) so URLs stay short. */
function compact(params: SearchParams): Partial<SearchParams> {
  return Object.fromEntries(
    Object.entries(params).filter(([, v]) => {
      if (v == null) return false;
      if (typeof v === 'string') return v.trim() !== '';
      if (Array.isArray(v)) return v.length > 0;
      return true;
    }),
  );
}

const cardPath = (id: string) => `/cards/${encodeURIComponent(id)}`;

/** Typed client for the card and price endpoints (arquitetura §4.3). Errors reject with `ApiError`. */
export function createCardApi(client: AxiosInstance) {
  return {
    /** Name suggestions: prefix matches first, then similar names. `limit` 1–25, default 10. */
    async autocomplete(
      q: string,
      limit?: number,
      options: RequestOptions = {},
    ): Promise<CardSuggestion[]> {
      const res = await client.get<CardSuggestion[]>('/cards/autocomplete', {
        params: { q, limit },
        ...options,
      });
      return res.data;
    },

    async search(
      params: SearchParams = {},
      options: RequestOptions = {},
    ): Promise<Page<CardSummary>> {
      const res = await client.get<Page<CardSummary>>('/cards/search', {
        params: compact(params),
        ...options,
      });
      return res.data;
    },

    /** By Scryfall ID or oracle ID; rejects with a 404 `ApiError` if the card does not exist. */
    async getCard(id: string, options: RequestOptions = {}): Promise<CardDetail> {
      const res = await client.get<CardDetail>(cardPath(id), options);
      return res.data;
    },

    /** Last `days` days (1–3650, default 90), oldest first; `[]` when there is no history. */
    async getPriceTrend(
      id: string,
      days?: number,
      options: RequestOptions = {},
    ): Promise<PricePoint[]> {
      const res = await client.get<PricePoint[]>(`${cardPath(id)}/prices`, {
        params: { days },
        ...options,
      });
      return res.data;
    },
  };
}

export type CardApi = ReturnType<typeof createCardApi>;

export const cardApi = createCardApi(http);
