import type { AxiosInstance } from 'axios';
import type { RequestOptions } from './cards';
import { http } from './http';
import type { CardTournaments, DeckDetail } from '@/types/api';

/** Typed client for the tournament decks (proposta 016, arquitetura §4.3). Errors reject with `ApiError`. */
export function createDeckApi(client: AxiosInstance) {
  return {
    /** How much the card is played in the last 4 weeks, by format, and its newest decks; 404 for an unknown card. */
    async cardTournaments(cardId: string, options: RequestOptions = {}): Promise<CardTournaments> {
      const res = await client.get<CardTournaments>(
        `/cards/${encodeURIComponent(cardId)}/tournaments`,
        options,
      );
      return res.data;
    },

    /** A tournament deck with its cards and price; 404 for an unknown deck. */
    async deck(id: string | number, options: RequestOptions = {}): Promise<DeckDetail> {
      const res = await client.get<DeckDetail>(`/decks/${encodeURIComponent(String(id))}`, options);
      return res.data;
    },
  };
}

export type DeckApi = ReturnType<typeof createDeckApi>;

export const deckApi = createDeckApi(http);
