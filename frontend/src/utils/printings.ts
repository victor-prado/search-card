import type { CardDetail, CardPrinting } from '@/types/api';
import type { UsageValue } from './usage-events';
import { foldText } from './format';

/**
 * The "Impressão" combobox of the detail page (proposal 015): which printing is shown, how the list is
 * filtered and sorted, and what a printing changes on the page. Pure functions, tested in printings.test.ts.
 */

export type PrintingSort = 'newest' | 'cheapest';

/** `?impressao=` value: `mid-47`, `plst-UMA-225`. Set codes have no "-", so the first one splits it. */
export function printingParam(p: Pick<CardPrinting, 'setCode' | 'collectorNumber'>): string {
  return `${p.setCode}-${p.collectorNumber}`;
}

/** The printing a `?impressao=` value names, or null (unknown values are ignored). */
export function findPrinting(
  printings: readonly CardPrinting[],
  param: string | null | undefined,
): CardPrinting | null {
  if (!param) return null;
  return printings.find((p) => printingParam(p) === param) ?? null;
}

function price(p: CardPrinting): number | null {
  return p.priceBrl ?? p.priceUsd;
}

/** Newest first, as the API sends them, or cheapest first with the ones without a price at the end. */
export function sortPrintings(
  printings: readonly CardPrinting[],
  sort: PrintingSort,
): CardPrinting[] {
  if (sort === 'newest') return [...printings];
  return [...printings].sort((a, b) => {
    const pa = price(a);
    const pb = price(b);
    if (pa == null || pb == null) return pa == null ? (pb == null ? 0 : 1) : -1;
    return pa - pb;
  });
}

/**
 * The printings whose set name, set code, year or collector number contain every word of `query`,
 * ignoring case and accents; only the ones that also came out in Portuguese with `portugueseOnly`.
 */
export function filterPrintings(
  printings: readonly CardPrinting[],
  query: string,
  portugueseOnly: boolean,
): CardPrinting[] {
  const words = foldText(query).split(/\s+/).filter(Boolean);
  return printings.filter((p) => {
    if (portugueseOnly && !p.inPortuguese) return false;
    const text = foldText(
      `${p.setName} ${p.setCode} ${p.releasedAt.slice(0, 4)} ${p.collectorNumber}`,
    );
    return words.every((w) => text.includes(w));
  });
}

/** The position of a chosen printing in the list as shown, in the buckets of `printing_select`. */
export function printingPosition(index: number): UsageValue<'printing_select', 'position'> {
  if (index === 0) return '1';
  if (index < 5) return '2-5';
  if (index < 20) return '6-20';
  return '21+';
}

/**
 * The card with `printing`'s image (each face's, on double-faced cards), artist, set and price. The text,
 * faces, legality and rulings are the card's and stay (proposal 015). The image goes as Scryfall has it,
 * with its own artist (PRD §8).
 */
export function withPrinting(card: CardDetail, printing: CardPrinting): CardDetail {
  return {
    ...card,
    imageUrl: printing.imageUrl,
    artist: printing.artist,
    setCode: printing.setCode,
    setName: printing.setName,
    releasedAt: printing.releasedAt,
    priceUsd: printing.priceUsd,
    priceBrl: printing.priceBrl,
    faces: card.faces.map((face) => {
      const pf = printing.faces.find((f) => f.index === face.index);
      // Without an image per face (split, adventure), the faces have none either: the card's image is used
      return { ...face, imageUrl: pf?.imageUrl ?? (printing.faces.length ? face.imageUrl : null) };
    }),
  };
}

/** "MID · 2021": the set code and year of a printing or of the card's representative one. */
export function printingLine(setCode: string | null, releasedAt: string | null): string {
  return [setCode?.toUpperCase(), releasedAt?.slice(0, 4)].filter(Boolean).join(' · ');
}
