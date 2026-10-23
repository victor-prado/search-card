import { describe, expect, it } from 'vitest';
import {
  FORMATS,
  findIgnoringAccents,
  foldText,
  formatPriceBrl,
  formatPriceIn,
  formatPriceUsd,
  ligaMagicUrl,
  priceCurrency,
  priceIn,
  translatedName,
} from './format';

describe('Portuguese names', () => {
  it('folds case and accents like the backend', () => {
    expect(foldText('Contramágica')).toBe('contramagica');
    expect(foldText('Aberração Insetídea')).toBe('aberracao insetidea');
    expect(foldText('Lightning Bolt')).toBe('lightning bolt');
  });

  it('shows the Portuguese name only when it differs from the English one', () => {
    expect(translatedName('Lightning Bolt', 'Raio')).toBe('Raio');
    expect(translatedName('Lightning Bolt', null)).toBeNull();
    expect(translatedName('Lightning Bolt', undefined)).toBeNull();
    // Some Portuguese printings kept the English name
    expect(translatedName('Delver of Secrets', 'Delver of Secrets')).toBeNull();
    expect(translatedName('Arlinn Kord', 'ARLINN KORD')).toBeNull();
  });

  it('finds the typed text ignoring case and accents, in the original indexes', () => {
    expect(findIgnoringAccents('Contramágica', 'contramag')).toEqual([0, 9]);
    expect(findIgnoringAccents('Contramágica', 'magica')).toEqual([6, 12]);
    expect(findIgnoringAccents('Relâmpago em Cadeia', 'RELAMP')).toEqual([0, 6]);
    expect(findIgnoringAccents('Lightning Bolt', 'bolt')).toEqual([10, 14]);
    expect(findIgnoringAccents('Lightning Bolt', 'raio')).toBeNull();
    expect(findIgnoringAccents('Lightning Bolt', '')).toBeNull();
  });

  it('keeps the indexes right with decomposed accents in the text', () => {
    const decomposed = 'Contrama\u0301gica'; // á as a + combining acute
    expect(findIgnoringAccents(decomposed, 'gica')).toEqual([9, 13]);
    expect(findIgnoringAccents(decomposed, 'ma')).toEqual([6, 9]); // the accent stays with its "a"
    expect(findIgnoringAccents('Lótus', 'lo')).toEqual([0, 2]);
  });
});

describe('format filter', () => {
  it('offers the formats most popular in Brazil first', () => {
    expect(FORMATS.map((f) => f.key)).toEqual([
      'commander',
      'pauper',
      'standard',
      'modern',
      'pioneer',
      'legacy',
      'vintage',
    ]);
  });
});

describe('prices in reais', () => {
  // Intl separates the symbol with a no-break space
  const text = (s: string) => s.replace(/\u00a0/g, ' ');

  it('formats each currency', () => {
    expect(text(formatPriceBrl(5.54))).toBe('R$ 5,54');
    expect(text(formatPriceUsd(1.1))).toBe('US$ 1,10');
    expect(text(formatPriceIn(1234.5, 'BRL'))).toBe('R$ 1.234,50');
    expect(formatPriceBrl(null)).toBe('—');
  });

  it('uses reais only when every priced item has them, so a list never mixes currencies', () => {
    const inReais = { priceUsd: 1.1, priceBrl: 5.54 };
    const noPrice = { priceUsd: null, priceBrl: null };
    const noRate = { priceUsd: 0.5, priceBrl: null };
    expect(priceCurrency([inReais, noPrice])).toBe('BRL');
    expect(priceCurrency([inReais, noRate])).toBe('USD');
    expect(priceCurrency([])).toBe('BRL');
    expect(priceIn(inReais, 'BRL')).toBe(5.54);
    expect(priceIn(inReais, 'USD')).toBe(1.1);
  });
});

describe('LigaMagic link', () => {
  const url = (card: string) => `https://www.ligamagic.com.br/?view=cards%2Fcard&card=${card}`;

  it('opens the card page by its English name, written as LigaMagic does', () => {
    expect(ligaMagicUrl('Lightning Bolt', 'normal')).toBe(url('Lightning+Bolt'));
    // Checked by hand on LigaMagic: double-faced by the front, split and adventure whole
    expect(ligaMagicUrl('Delver of Secrets // Insectile Aberration', 'transform')).toBe(
      url('Delver+of+Secrets'),
    );
    expect(ligaMagicUrl('Fire // Ice', 'split')).toBe(url('Fire+%2F%2F+Ice'));
    expect(ligaMagicUrl('Bonecrusher Giant // Stomp', 'adventure')).toBe(
      url('Bonecrusher+Giant+%2F%2F+Stomp'),
    );
    expect(ligaMagicUrl('Akki Lavarunner // Tok-Tok, Volcano Born', 'flip')).toBe(
      url('Akki+Lavarunner+%2F%2F+Tok-Tok%2C+Volcano+Born'),
    );
    expect(ligaMagicUrl('Sheoldred, the Apocalypse', 'normal')).toBe(
      url('Sheoldred%2C+the+Apocalypse'),
    );
    expect(ligaMagicUrl("Urza's Saga", 'saga')).toBe(url('Urza%27s+Saga'));
  });
});
