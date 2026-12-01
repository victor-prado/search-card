import { describe, expect, it } from 'vitest';
import type { DeckCard } from '@/types/api';
import {
  cardGroup,
  copiesLabel,
  deckPlace,
  deckResult,
  deckSize,
  formatShareDetail,
  mainDeckGroups,
  shareLabel,
  sharePercent,
  sideboard,
  twoColumns,
} from './decks';

const card = (name: string, typeLine: string, quantity: number, isSideboard = false): DeckCard => ({
  id: name,
  name,
  printedName: null,
  typeLine,
  manaCost: null,
  cmc: null,
  imageUrl: null,
  quantity,
  sideboard: isSideboard,
  priceUsd: null,
  priceBrl: null,
});

describe('the "Em torneios" texts', () => {
  it('share and copies', () => {
    expect(shareLabel(0.23)).toBe('23% dos decks');
    expect(shareLabel(0.004)).toBe('menos de 1% dos decks');
    expect(sharePercent(0.751)).toBe('75%');
    expect(copiesLabel(1)).toBe('1 cópia');
    expect(copiesLabel(4)).toBe('4 cópias');
    expect(formatShareDetail({ avgCopies: 3.6, mainboardShare: 1 })).toBe('3,6 cópias em média');
    expect(formatShareDetail({ avgCopies: 2, mainboardShare: 0.25 })).toBe(
      '2,0 cópias em média · principalmente no sideboard',
    );
  });

  it('how a deck did', () => {
    expect(deckResult({ placement: 3, players: 50, record: '4-2' })).toBe('3º de 50 jogadores');
    expect(deckResult({ placement: 3, players: null, record: null })).toBe('3º lugar');
    expect(deckResult({ placement: null, players: null, record: '5-0' })).toBe('5-0');
    expect(deckPlace({ placement: 3, record: '4-2' })).toBe('3º lugar');
    expect(deckPlace({ placement: null, record: '5-0' })).toBe('5-0');
    expect(deckPlace({ placement: null, record: null })).toBeNull();
  });
});

describe('the deck list', () => {
  it('groups a card by its front face', () => {
    expect(cardGroup('Creature — Human Wizard // Creature — Human Insect')).toBe('creature');
    expect(cardGroup('Artifact Creature — Golem')).toBe('creature');
    expect(cardGroup('Land Creature — Forest Dryad')).toBe('creature');
    expect(cardGroup('Artifact Land')).toBe('land');
    expect(cardGroup('Basic Land — Island')).toBe('land');
    expect(cardGroup('Legendary Planeswalker — Ajani')).toBe('planeswalker');
    expect(cardGroup('Instant // Instant')).toBe('instant');
    expect(cardGroup('Kindred Sorcery — Goblin')).toBe('sorcery');
    expect(cardGroup('Legendary Enchantment Artifact')).toBe('artifact');
    expect(cardGroup(null)).toBe('other');
  });

  it('splits the main deck by kind, and the sideboard apart', () => {
    const cards = [
      card('Island', 'Basic Land — Island', 18),
      card('Delver of Secrets', 'Creature — Human Wizard // Creature — Human Insect', 4),
      card('Counterspell', 'Instant', 4),
      card('Ponder', 'Sorcery', 4),
      card('Hydroblast', 'Instant', 3, true),
    ];

    expect(mainDeckGroups(cards).map((g) => [g.label, g.count])).toEqual([
      ['Criaturas', 4],
      ['Mágicas instantâneas', 4],
      ['Feitiços', 4],
      ['Terrenos', 18],
    ]);
    expect(sideboard(cards)).toMatchObject({ label: 'Sideboard', count: 3 });
    expect(sideboard(cards.filter((c) => !c.sideboard))).toBeNull();
    expect(deckSize(cards)).toEqual({ main: 30, side: 3 });
  });

  it('balances two columns', () => {
    const g = (n: number) => ({ cards: Array.from({ length: n }) });
    const [left, right] = twoColumns([g(4), g(6), g(2), g(1)]);

    // With the titles: 5 left, 7 right; the 2 goes left (8), then the 1 right (9)
    expect(left.map((x) => x.cards.length)).toEqual([4, 2]);
    expect(right.map((x) => x.cards.length)).toEqual([6, 1]);
  });
});
