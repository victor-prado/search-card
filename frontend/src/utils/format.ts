import type { Color, ColorFilterValue, Legality, Rarity } from '@/types/api';

export const RARITY_LABELS: Record<Rarity, string> = {
  common: 'Comum',
  uncommon: 'Incomum',
  rare: 'Rara',
  mythic: 'Mítica',
  special: 'Especial',
  bonus: 'Bônus',
};

export const COLOR_LABELS: Record<ColorFilterValue, string> = {
  W: 'Branco',
  U: 'Azul',
  B: 'Preto',
  R: 'Vermelho',
  G: 'Verde',
  C: 'Incolor',
};

/**
 * The formats the filter offers, as in the mockup; keys are Scryfall's. Most popular in Brazil first,
 * like the detail's legality table (FORMAT_ORDER in the backend's CardDetailService).
 */
export const FORMATS: ReadonlyArray<{ key: string; label: string }> = [
  { key: 'commander', label: 'Commander' },
  { key: 'pauper', label: 'Pauper' },
  { key: 'standard', label: 'Standard' },
  { key: 'modern', label: 'Modern' },
  { key: 'pioneer', label: 'Pioneer' },
  { key: 'legacy', label: 'Legacy' },
  { key: 'vintage', label: 'Vintage' },
];

/** Scryfall format key → label; unknown keys are capitalized (`historic` → `Historic`). */
export function formatLabel(key: string): string {
  return FORMATS.find((f) => f.key === key)?.label ?? key.charAt(0).toUpperCase() + key.slice(1);
}

export function rarityLabel(rarity: Rarity | null | undefined): string {
  return rarity ? (RARITY_LABELS[rarity] ?? rarity) : '—';
}

const number = new Intl.NumberFormat('pt-BR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});
const usd = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'USD' });
const brl = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

/** `0,21` — for columns already labeled with the currency. Prices are estimates (PRD §8). */
export function formatPrice(value: number | null | undefined): string {
  return value == null ? '—' : number.format(value);
}

/** `US$ 1,10`. */
export function formatPriceUsd(value: number | null | undefined): string {
  return value == null ? '—' : usd.format(value);
}

/** `R$ 5,54`. */
export function formatPriceBrl(value: number | null | undefined): string {
  return value == null ? '—' : brl.format(value);
}

/**
 * Prices are shown in reais, converted from Scryfall's dollar by the Banco Central's rate (proposal
 * 009); in dollars only while there is no rate yet. A list or a chart is all in one currency.
 */
export type Currency = 'BRL' | 'USD';

interface Priced {
  priceUsd: number | null;
  priceBrl: number | null;
}

/** `BRL` when every item with a price also has it in reais, else `USD` for all of them. */
export function priceCurrency(items: readonly Priced[]): Currency {
  return items.every((i) => i.priceUsd == null || i.priceBrl != null) ? 'BRL' : 'USD';
}

export function priceIn(item: Priced, currency: Currency): number | null {
  return currency === 'BRL' ? item.priceBrl : item.priceUsd;
}

/** `R$ 5,54` or `US$ 1,10`. */
export function formatPriceIn(value: number | null | undefined, currency: Currency): string {
  return currency === 'BRL' ? formatPriceBrl(value) : formatPriceUsd(value);
}

/** Layouts with a back face to flip to; shown as a "DFC" badge. */
const DOUBLE_FACED = new Set(['transform', 'modal_dfc', 'reversible_card']);

export function isDoubleFaced(layout: string): boolean {
  return DOUBLE_FACED.has(layout);
}

/**
 * The card's page on LigaMagic, where Brazilian stores list their prices (proposal 009): only a link,
 * none of their data. By the English name, written as LigaMagic does (checked by hand on 2026-10-23):
 * split cards whole (`Fire // Ice`), adventures with a single slash (`Bonecrusher Giant / Stomp`) and
 * double-faced cards by the front face (`Delver of Secrets`). Any other part opens LigaMagic's search.
 */
export function ligaMagicUrl(name: string, layout: string): string {
  const card =
    layout === 'split'
      ? name
      : layout === 'adventure'
        ? name.replaceAll(' // ', ' / ')
        : splitCardName(name).front;
  const params = new URLSearchParams({ view: 'cards/card', card });
  return `https://www.ligamagic.com.br/?${params.toString()}`;
}

/** `Delver of Secrets // Insectile Aberration` → front and the rest, so the back can be dimmed. */
export function splitCardName(name: string): { front: string; back: string | null } {
  const i = name.indexOf(' // ');
  return i < 0 ? { front: name, back: null } : { front: name.slice(0, i), back: name.slice(i + 4) };
}

/**
 * The official Portuguese name worth showing next to `name` (PRD §3.5): null without one, or when the
 * Portuguese printing kept the English name.
 */
export function translatedName(
  name: string,
  printedName: string | null | undefined,
): string | null {
  return printedName && foldText(printedName) !== foldText(name) ? printedName : null;
}

/** Lowercase without accents (`Contramágica` → `contramagica`), as the backend compares Portuguese names. */
export function foldText(text: string): string {
  return text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
}

/**
 * Where `query` appears in `text`, ignoring case and accents, as `[start, end)` indexes of `text`
 * (`contramag` in `Contramágica` → `[0, 9]`); null when it does not.
 */
export function findIgnoringAccents(text: string, query: string): [number, number] | null {
  const folded: string[] = [];
  const origin: number[] = []; // index in `text` of each folded char
  Array.from(text).reduce((at, char) => {
    for (const c of foldText(char)) {
      folded.push(c);
      origin.push(at);
    }
    return at + char.length;
  }, 0);
  const needle = foldText(query);
  const i = needle ? folded.join('').indexOf(needle) : -1;
  if (i < 0) return null;
  const last = origin[i + needle.length - 1]!;
  let end = last + (text.codePointAt(last)! > 0xffff ? 2 : 1);
  // Keep a combining accent with its letter ("a" + "◌́")
  while (end < text.length && foldText(text[end]!) === '') end++;
  return [origin[i]!, end];
}

/** Joins color labels: `['U', 'R']` → `Azul e Vermelho`. */
export function colorList(colors: readonly (Color | 'C')[]): string {
  const labels = colors.map((c) => COLOR_LABELS[c]);
  return labels.length <= 1
    ? (labels[0] ?? '')
    : `${labels.slice(0, -1).join(', ')} e ${labels[labels.length - 1]}`;
}

/**
 * Scryfall's smaller rendition of the same image (`/normal/` → `/small/`), for list thumbnails.
 * Same picture, just fewer bytes — never cropped or altered (PRD §8).
 */
export function thumbnailUrl(imageUrl: string | null): string | null {
  return imageUrl?.replace('cards.scryfall.io/normal/', 'cards.scryfall.io/small/') ?? null;
}

/** Scryfall format keys → names, for the legality table. */
const FORMAT_NAMES: Record<string, string> = {
  standard: 'Standard',
  future: 'Future',
  historic: 'Historic',
  timeless: 'Timeless',
  gladiator: 'Gladiator',
  pioneer: 'Pioneer',
  modern: 'Modern',
  legacy: 'Legacy',
  pauper: 'Pauper',
  vintage: 'Vintage',
  penny: 'Penny Dreadful',
  commander: 'Commander',
  oathbreaker: 'Oathbreaker',
  standardbrawl: 'Standard Brawl',
  brawl: 'Brawl',
  competitivebrawl: 'Competitive Brawl',
  alchemy: 'Alchemy',
  paupercommander: 'Pauper Commander',
  duel: 'Duel Commander',
  oldschool: 'Old School',
  premodern: 'Premodern',
  predh: 'PreDH',
  tlr: 'TLR',
};

export function formatName(key: string): string {
  return FORMAT_NAMES[key] ?? formatLabel(key);
}

export const LEGALITY_LABELS: Record<Legality, string> = {
  legal: 'Legal',
  not_legal: 'Não legal',
  restricted: 'Restrita',
  banned: 'Banida',
};

/** The layout chip of the detail page, e.g. `Transform · DFC`; null for plain single-faced cards. */
const LAYOUT_LABELS: Record<string, string> = {
  transform: 'Transform · DFC',
  modal_dfc: 'Modal · DFC',
  reversible_card: 'Reversível · DFC',
  split: 'Split',
  adventure: 'Aventura',
  flip: 'Flip',
  meld: 'Meld',
};

export function layoutLabel(layout: string): string | null {
  if (layout === 'normal') return null;
  return (
    LAYOUT_LABELS[layout] ?? layout.charAt(0).toUpperCase() + layout.slice(1).replace(/_/g, ' ')
  );
}

const shortDate = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit',
  month: 'short',
  timeZone: 'UTC',
});
const longDate = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeZone: 'UTC' });

/** `2026-10-07` → `07 de out.` */
export function formatShortDate(date: string): string {
  return shortDate.format(new Date(`${date}T00:00:00Z`));
}

/** `2026-10-07` → `07/10/2026` */
export function formatDate(date: string): string {
  return longDate.format(new Date(`${date}T00:00:00Z`));
}
