import type { Color, ColorFilterValue, Rarity } from '@/types/api';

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

/** The formats the filter offers, as in the mockup; keys are Scryfall's. */
export const FORMATS: ReadonlyArray<{ key: string; label: string }> = [
  { key: 'standard', label: 'Standard' },
  { key: 'pioneer', label: 'Pioneer' },
  { key: 'modern', label: 'Modern' },
  { key: 'legacy', label: 'Legacy' },
  { key: 'vintage', label: 'Vintage' },
  { key: 'commander', label: 'Commander' },
  { key: 'pauper', label: 'Pauper' },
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
const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'USD' });

/** `0,21` — for columns already labeled "USD". Prices are estimates (PRD §8). */
export function formatPrice(value: number | null | undefined): string {
  return value == null ? '—' : number.format(value);
}

/** `US$ 1,10`. */
export function formatPriceUsd(value: number | null | undefined): string {
  return value == null ? '—' : currency.format(value);
}

/** Layouts with a back face to flip to; shown as a "DFC" badge. */
const DOUBLE_FACED = new Set(['transform', 'modal_dfc', 'reversible_card']);

export function isDoubleFaced(layout: string): boolean {
  return DOUBLE_FACED.has(layout);
}

/** `Delver of Secrets // Insectile Aberration` → front and the rest, so the back can be dimmed. */
export function splitCardName(name: string): { front: string; back: string | null } {
  const i = name.indexOf(' // ');
  return i < 0 ? { front: name, back: null } : { front: name.slice(0, i), back: name.slice(i + 4) };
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
