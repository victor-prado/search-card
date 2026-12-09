import type { CardRef, DeckCard, FormatShare } from '@/types/api';

/**
 * The texts and groups of the tournament decks (propostas 016 e 017): the "Em torneios" section of the detail and
 * the deck page.
 */

/** Scryfall's key of Commander: the cEDH decks of TopDeck.gg (proposta 017). */
export const COMMANDER = 'commander';

/**
 * A commander as players call it, in the "Mais com" of the detail: the front face, up to the comma
 * (`Kinnan, Bonder Prodigy` → `Kinnan`; `Tymna the Weaver` stays whole).
 */
export function commanderShortName(name: string): string {
  return name.split(' // ')[0]!.split(',')[0]!.trim();
}

/** A commander or a pair: `Kinnan`, `Rograkh e Thrasios`. */
export function commandersLabel(cards: readonly CardRef[]): string {
  return cards.map((c) => commanderShortName(c.name)).join(' e ');
}

/** Where the decks of the formats shown come from, for the note under the title. */
export function tournamentSources(formats: readonly Pick<FormatShare, 'format'>[]): string {
  const cedh = formats.some((f) => f.format === COMMANDER);
  const mtgo = formats.some((f) => f.format !== COMMANDER);
  if (cedh && mtgo) return 'no Magic Online e no TopDeck.gg';
  return cedh ? 'no TopDeck.gg' : 'no Magic Online';
}

const decimal = new Intl.NumberFormat('pt-BR', {
  maximumFractionDigits: 1,
  minimumFractionDigits: 1,
});

/** `23%`; `menos de 1%` when it rounds to zero. */
export function sharePercent(share: number): string {
  const pct = Math.round(share * 100);
  return pct === 0 && share > 0 ? 'menos de 1%' : `${pct}%`;
}

/** `23% dos decks`; in Commander, `23% dos decks de cEDH`. */
export function shareLabel(share: number, format?: string): string {
  return `${sharePercent(share)} dos decks${format === COMMANDER ? ' de cEDH' : ''}`;
}

/** `1 cópia`, `4 cópias`. */
export function copiesLabel(n: number): string {
  return `${n} ${n === 1 ? 'cópia' : 'cópias'}`;
}

/** `3,6 cópias em média`, and `principalmente no sideboard` when most copies are there. */
export function formatShareDetail(f: Pick<FormatShare, 'avgCopies' | 'mainboardShare'>): string {
  const avg = `${decimal.format(f.avgCopies)} ${f.avgCopies === 1 ? 'cópia' : 'cópias'} em média`;
  return f.mainboardShare < 0.5 ? `${avg} · principalmente no sideboard` : avg;
}

interface DeckResult {
  placement: number | null;
  players?: number | null;
  record: string | null;
}

/** How a deck did, in a list: `3º de 50 jogadores`, `3º lugar` without the count, or the record `5-0`. */
export function deckResult(d: DeckResult): string {
  if (d.placement != null) {
    return d.players ? `${d.placement}º de ${d.players} jogadores` : `${d.placement}º lugar`;
  }
  return d.record ?? '';
}

/** How a deck did, in its title: `3º lugar` or `5-0`; null when the source says neither. */
export function deckPlace(d: DeckResult): string | null {
  if (d.placement != null) return `${d.placement}º lugar`;
  return d.record || null;
}

/** The kinds of card a deck list is split into, in the order the page shows them. */
export const CARD_GROUPS = [
  { key: 'creature', label: 'Criaturas', match: 'Creature' },
  { key: 'planeswalker', label: 'Planeswalkers', match: 'Planeswalker' },
  { key: 'battle', label: 'Batalhas', match: 'Battle' },
  { key: 'instant', label: 'Mágicas instantâneas', match: 'Instant' },
  { key: 'sorcery', label: 'Feitiços', match: 'Sorcery' },
  { key: 'artifact', label: 'Artefatos', match: 'Artifact' },
  { key: 'enchantment', label: 'Encantamentos', match: 'Enchantment' },
  { key: 'land', label: 'Terrenos', match: 'Land' },
  { key: 'other', label: 'Outras', match: null },
] as const;

export type CardGroupKey = (typeof CARD_GROUPS)[number]['key'];

/**
 * The group of a card, by the front face's type line: a creature that is also an artifact or a land is a creature,
 * an artifact land is a land (it is played as one), and so on in the order of [CARD_GROUPS].
 */
export function cardGroup(typeLine: string | null): CardGroupKey {
  const front = (typeLine ?? '').split(' // ')[0]!.split(' — ')[0]!;
  const words = new Set(front.split(/\s+/));
  if (words.has('Land') && !words.has('Creature')) return 'land';
  return CARD_GROUPS.find((g) => g.match && words.has(g.match))?.key ?? 'other';
}

export interface CardGroup {
  key: CardGroupKey | 'sideboard';
  label: string;
  /** Copies, not lines. */
  count: number;
  cards: DeckCard[];
}

const copies = (cards: readonly DeckCard[]) => cards.reduce((n, c) => n + c.quantity, 0);

/** The main deck split into [CARD_GROUPS] (only those it has), keeping the API's order inside each. */
export function mainDeckGroups(cards: readonly DeckCard[]): CardGroup[] {
  const main = cards.filter((c) => !c.sideboard && !c.commander);
  return CARD_GROUPS.flatMap((g) => {
    const inGroup = main.filter((c) => cardGroup(c.typeLine) === g.key);
    return inGroup.length
      ? [{ key: g.key, label: g.label, count: copies(inGroup), cards: inGroup }]
      : [];
  });
}

/** The commanders of a Commander deck (one or two), apart from the main deck. */
export function commanders(cards: readonly DeckCard[]): DeckCard[] {
  return cards.filter((c) => c.commander);
}

export function sideboard(cards: readonly DeckCard[]): CardGroup | null {
  const side = cards.filter((c) => c.sideboard);
  return side.length
    ? { key: 'sideboard', label: 'Sideboard', count: copies(side), cards: side }
    : null;
}

export function deckSize(cards: readonly DeckCard[]): { main: number; side: number } {
  return {
    main: copies(cards.filter((c) => !c.sideboard)),
    side: copies(cards.filter((c) => c.sideboard)),
  };
}

/**
 * The groups in two columns of about the same height (in lines, a title counting as one): each group goes to the
 * shorter column, in order, so a long list of instants does not leave the creatures alone.
 */
export function twoColumns<T extends { cards: readonly unknown[] }>(
  groups: readonly T[],
): [T[], T[]] {
  const columns: [T[], T[]] = [[], []];
  const heights = [0, 0];
  for (const g of groups) {
    const k = heights[0]! <= heights[1]! ? 0 : 1;
    columns[k].push(g);
    heights[k]! += g.cards.length + 1;
  }
  return columns;
}
