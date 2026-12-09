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

/** Languages of the official translations; today only Portuguese (PRD §3.5). */
export type TranslationLang = 'pt';

/** `GET /api/cards/autocomplete` item (`card/domain/CardSuggestion.kt`). */
export interface CardSuggestion {
  id: string;
  name: string;
  typeLine: string | null;
  manaCost: string | null;
  /** Official Portuguese name; null when the card was never printed in Portuguese. */
  printedName: string | null;
  /** Which name matched what was typed: `name` (en) or `printedName` (pt). */
  matchedLang: 'en' | TranslationLang;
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
  /** `priceUsd` in reais at the newest exchange rate (proposal 009); null without a price or a rate. */
  priceBrl: number | null;
  /** Official Portuguese name; null when the card was never printed in Portuguese. */
  printedName: string | null;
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
  /** Name of the representative printing's set; null when that printing is online-only (proposal 015). */
  setName: string | null;
  releasedAt: string | null;
  imageUrl: string | null;
  artist: string | null;
  priceUsd: number | null;
  /** `priceUsd` in reais at `exchangeRate` (proposal 009); null without a price or a rate. */
  priceBrl: number | null;
  /** The newest dollar rate, the one `priceBrl` uses; null before the first exchange rate sync. */
  exchangeRate: ExchangeRate | null;
  /** ISO timestamp of the Scryfall data. */
  updatedAt: string | null;
  /** Format → legality, in Scryfall's format order. */
  legalities: Record<string, Legality>;
  /** Faces in order; empty for single-faced cards. */
  faces: CardFace[];
  /**
   * Official printed text by language; empty when the card was never printed in Portuguese (PRD §3.5).
   * Printed text can predate errata: `oracleText` stays the reference.
   */
  translations: Partial<Record<TranslationLang, CardTranslation>>;
  /** Wizards rulings (proposal 007), in English as published, oldest first; empty without any. */
  rulings: CardRuling[];
  /**
   * How many paper printings the card has (proposal 015); 0 for online-only cards. The list itself comes from
   * `cardApi.printings`, only when the "Impressão" combobox opens.
   */
  printingsCount: number;
}

/** `GET /api/cards/{id}/printings` item (`card/domain/CardPrinting.kt`): one paper printing of a card. */
export interface CardPrinting {
  /** Scryfall ID of this printing. */
  id: string;
  setCode: string;
  setName: string;
  /** Text: "51", "51s", "★12". */
  collectorNumber: string;
  /** "en", or the only language the printing came out in. */
  lang: string;
  /** ISO date. */
  releasedAt: string;
  rarity: Rarity | null;
  /** Scryfall's `normal` image; for transform / modal DFCs, the front's. */
  imageUrl: string | null;
  /** Only when the faces have their own image (transform / modal DFC); empty otherwise. */
  faces: CardPrintingFace[];
  /** Must stay visible next to the image (PRD §8). */
  artist: string | null;
  /** Non-foil; estimate only (PRD §8). */
  priceUsd: number | null;
  /** `priceUsd` in reais at the newest rate (proposal 009); null without a price or a rate. */
  priceBrl: number | null;
  /** The set also came out in Portuguese. */
  inPortuguese: boolean;
  /** The printing the rest of the app shows (`CardDetail.id`). */
  representative: boolean;
}

/** A face of a printing with its own image (`CardPrinting.Face`), same `index` as in `CardDetail.faces`. */
export interface CardPrintingFace {
  index: number;
  imageUrl: string;
  artist: string | null;
}

/** One Wizards ruling of a card. */
export interface CardRuling {
  /** ISO date, e.g. `2021-09-24`. */
  publishedAt: string;
  comment: string;
}

/** A translated face (`CardDetail.TranslationFace`), same `index` as in `CardDetail.faces`. */
export interface CardTranslationFace {
  index: number;
  printedName: string | null;
  printedTypeLine: string | null;
  printedText: string | null;
  /** Only for faces with their own image (transform / modal DFC). */
  imageUrl: string | null;
}

/** One printing's official translation (`CardDetail.Translation`). */
export interface CardTranslation {
  /** Faces joined by " // ", like `CardDetail.name`. */
  printedName: string | null;
  printedTypeLine: string | null;
  /** Faces joined; show `faces` instead for multi-face cards. */
  printedText: string | null;
  /** Empty for single-faced cards. */
  faces: CardTranslationFace[];
  /** Null when Scryfall only has a placeholder: then keep `CardDetail.imageUrl`. */
  imageUrl: string | null;
  /** Who illustrated that printing: the credit that goes with `imageUrl` (PRD §8). */
  artist: string | null;
  /** The translated printing, not the representative one. */
  setCode: string | null;
  releasedAt: string | null;
}

/** The Banco Central's PTAX sell rate on `date` (`price/domain/ExchangeRate.kt`). */
export interface ExchangeRate {
  /** ISO date. */
  date: string;
  /** What one US dollar costs in reais. */
  usdBrl: number;
}

/** The "Em torneios" section of the detail (propostas 016 e 017, `deck/domain/Decks.kt`). */
export interface CardTournaments {
  /** ISO date: the first day of the last 4 weeks. */
  since: string;
  /** Formats with a deck with the card in the period, most played first; empty when nobody played it. */
  formats: FormatShare[];
  /** The newest decks with the card, at most five. */
  decks: DeckSummary[];
}

export interface FormatShare {
  /** Scryfall's key: `pauper`, `modern`, `commander` (cEDH, from TopDeck.gg). */
  format: string;
  deckCount: number;
  decksWithCard: number;
  /** 0 to 1. */
  share: number;
  /** Copies per deck that has the card (always about 1 in Commander, where it is not shown). */
  avgCopies: number;
  /** 0 to 1: the part of those copies in the main deck. */
  mainboardShare: number;
  /** Commander only: the commanders most often leading the decks with the card among the 99, at most three. */
  commanders: CommanderPick[];
  /** Commander only: the decks the card leads itself; null when none. */
  commanding: Commanding | null;
}

/** A card by its detail route and English name. */
export interface CardRef {
  id: string;
  name: string;
}

/** A commander, or a pair (partners, a background), and the decks it leads among those with the card. */
export interface CommanderPick {
  /** One or two, in alphabetical order. */
  cards: CardRef[];
  decks: number;
}

export interface Commanding {
  decks: number;
  /** 0 to 1, of the format's decks. */
  share: number;
  /** The deck it led with the best placement. */
  best: DeckSummary;
}

export interface DeckSummary {
  id: number;
  event: string;
  eventType: string;
  format: string;
  /** ISO date. */
  playedOn: string;
  /** Null in a League. */
  players: number | null;
  /** The final rank in a Challenge; null in a League. */
  placement: number | null;
  /** `5-0`. */
  record: string | null;
  /** Copies of the card asked about. */
  copies: number;
  /** The commander, or the two, of a Commander deck; empty in the other formats. */
  commanders: CardRef[];
}

/** A tournament deck (`GET /decks/{id}`). Nothing about who played. */
export interface DeckDetail {
  id: number;
  event: Tournament;
  placement: number | null;
  record: string | null;
  /** Some card of the list did not match the catalog and is missing. */
  incomplete: boolean;
  /** The commanders first, then the main deck, then the sideboard; by mana value and name. */
  cards: DeckCard[];
  totalUsd: number;
  /** Null without a rate. */
  totalBrl: number | null;
  /** Cards without a price, left out of the totals. */
  cardsWithoutPrice: number;
  exchangeRate: ExchangeRate | null;
}

export interface Tournament {
  name: string;
  eventType: string;
  format: string;
  /** ISO date. */
  playedOn: string;
  players: number | null;
  /** `mtgo` or `topdeck`. */
  source: string;
  /** The event page at the source. */
  url: string;
}

export interface DeckCard {
  /** Scryfall ID of the representative printing: the card detail route. */
  id: string;
  name: string;
  printedName: string | null;
  typeLine: string | null;
  manaCost: string | null;
  cmc: number | null;
  /** Scryfall's `normal` image, for the preview. */
  imageUrl: string | null;
  quantity: number;
  sideboard: boolean;
  /** The commander, or one of the two, of a Commander deck. */
  commander: boolean;
  /** One copy; estimate only. */
  priceUsd: number | null;
  priceBrl: number | null;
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

/** POST /feedback: the "Opine" dialog. At least `usage` or `message` must have text. */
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
