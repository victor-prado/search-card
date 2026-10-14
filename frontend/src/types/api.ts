/**
 * DTOs of the backend API (arquitetura §4.3), mirroring the Kotlin classes field by field.
 * Absent values arrive as `null`; prices and mana values are JSON numbers, dates are ISO strings.
 */

/** W, U, B, R, G; C (colorless) is only a filter value, never part of a card's colors. */
export type Color = 'W' | 'U' | 'B' | 'R' | 'G';
export type ColorFilterValue = Color | 'C';

/** How a color filter compares (Scryfall: colors default to `at_least`, identity to `at_most`). */
export type ColorMatch = 'exact' | 'at_least' | 'at_most';

export type Rarity = 'common' | 'uncommon' | 'rare' | 'mythic' | 'special' | 'bonus';

export type Legality = 'legal' | 'not_legal' | 'restricted' | 'banned';

export type CardSort = 'relevance' | 'name' | 'cmc' | 'price' | 'released';

export type SortDirection = 'asc' | 'desc';

/** `GET /api/cards/autocomplete` item. */
export interface CardSuggestion {
  id: string;
  name: string;
  typeLine: string | null;
  manaCost: string | null;
}

/** One search result row (`card/domain/CardSummary.kt`). */
export interface CardSummary {
  id: string;
  name: string;
  /** normal, transform, modal_dfc, split, adventure… */
  layout: string;
  manaCost: string | null;
  typeLine: string | null;
  cmc: number | null;
  colors: Color[] | null;
  rarity: Rarity | null;
  setCode: string | null;
  /** ISO date, e.g. `2026-10-07`. */
  releasedAt: string | null;
  imageUrl: string | null;
  /** Must stay visible next to the image (PRD §8). */
  artist: string | null;
  /** Estimate only, never a sale price (PRD §8). */
  priceUsd: number | null;
}

/** A face of a multi-face card (`CardDetail.Face`). */
export interface CardFace {
  /** 0 = front. */
  index: number;
  name: string;
  manaCost: string | null;
  typeLine: string | null;
  oracleText: string | null;
  /** Text, since Scryfall uses `*`, `1+*`, `X`… */
  power: string | null;
  toughness: string | null;
  loyalty: string | null;
  defense: string | null;
  colors: Color[] | null;
  colorIndicator: Color[] | null;
  /** Only for faces with their own image (transform / modal DFC); otherwise use the card's image. */
  imageUrl: string | null;
}

/** `GET /api/cards/{id}` (`card/domain/CardDetail.kt`). */
export interface CardDetail {
  /** Scryfall ID of the representative printing. */
  id: string;
  oracleId: string;
  /** normal, transform, modal_dfc, split, adventure… — tells the UI how to show the faces. */
  layout: string;
  name: string;
  manaCost: string | null;
  cmc: number | null;
  typeLine: string | null;
  /** For multi-face cards, all faces' text joined; show `faces` instead. */
  oracleText: string | null;
  power: string | null;
  toughness: string | null;
  loyalty: string | null;
  defense: string | null;
  colors: Color[] | null;
  colorIndicator: Color[] | null;
  colorIdentity: Color[];
  rarity: Rarity | null;
  setCode: string | null;
  releasedAt: string | null;
  imageUrl: string | null;
  artist: string | null;
  priceUsd: number | null;
  /** ISO timestamp of the Scryfall data. */
  updatedAt: string | null;
  /** Format → legality, in Scryfall's format order. */
  legalities: Record<string, Legality>;
  /** Faces in order; empty for single-faced cards. */
  faces: CardFace[];
}

/** `GET /api/cards/{id}/prices` item. */
export interface PricePoint {
  /** ISO date (UTC). */
  date: string;
  priceUsd: number | null;
}

/** Paged response (`common/api/PageResponse.kt`). */
export interface Page<T> {
  content: T[];
  /** Zero-based. */
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** `GET /api/cards/search` parameters; all optional. See `SearchCriteria.kt` for rules and defaults. */
export interface SearchParams {
  /** Name, fuzzy. */
  q?: string;
  /** Oracle text: every term must appear; "quoted phrases" stay together. */
  text?: string;
  colors?: ColorFilterValue[];
  colorMatch?: ColorMatch;
  identity?: ColorFilterValue[];
  identityMatch?: ColorMatch;
  /** Type line: every term must appear. */
  type?: string;
  cmcMin?: number;
  cmcMax?: number;
  rarity?: Rarity[];
  /** Scryfall format key, e.g. `commander`. */
  format?: string;
  /** With `format`; default `legal`. */
  legality?: Legality;
  /** Default `relevance` with `q`, `name` without. */
  sort?: CardSort;
  dir?: SortDirection;
  /** Zero-based; default 0. */
  page?: number;
  /** 1–100; default 20. */
  size?: number;
}

/** RFC 9457 error body (`application/problem+json`). */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
}

/** POST /feedback: the "Dar feedback" dialog. At least `usage` or `message` must have text. */
export interface FeedbackForm {
  /** "Para que você usaria o Mana Bem?" (up to 2000 characters) */
  usage?: string;
  /** "Diga o que quiser" (up to 2000 characters) */
  message?: string;
  /** Optional, for the thanks on the "Sobre" page (up to 60 characters) */
  name?: string;
  /** Honeypot: a hidden field only bots fill; the backend then stores nothing */
  website?: string;
}
