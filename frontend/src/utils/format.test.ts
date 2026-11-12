import { describe, expect, it } from 'vitest';
import {
  FORMATS,
  findIgnoringAccents,
  foldText,
  formatFullDate,
  formatPriceBrl,
  formatPriceIn,
  formatPriceUsd,
  legalCount,
  legalityPill,
  legalityStatus,
  ligaMagicUrl,
  moreRulingsLabel,
  priceCurrency,
  priceIn,
  shownLegalities,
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

describe('formats', () => {
  it('offers the paper formats most played in Brazil first, then the MTG Arena ones', () => {
    expect(FORMATS.map((f) => f.key)).toEqual([
      'commander',
      'pauper',
      'standard',
      'modern',
      'pioneer',
      'legacy',
      'vintage',
      'historic',
      'timeless',
      'alchemy',
      'brawl',
    ]);
  });

  it('shows only those formats in the legality table, in their order', () => {
    const rows = shownLegalities({
      oathbreaker: 'legal',
      brawl: 'banned',
      penny: 'not_legal',
      standard: 'not_legal',
      commander: 'legal',
      vintage: 'restricted',
    });
    expect(rows).toEqual([
      { key: 'commander', label: 'Commander', status: 'legal' },
      { key: 'standard', label: 'Standard', status: 'not_legal' },
      { key: 'vintage', label: 'Vintage', status: 'restricted' },
      { key: 'brawl', label: 'Brawl', arena: true, status: 'banned' },
    ]);
    expect(shownLegalities({})).toEqual([]);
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

describe('rulings', () => {
  it('dates a ruling with the day, the short month and the year', () => {
    expect(formatFullDate('2021-09-24')).toBe('24 de set. de 2021');
    expect(formatFullDate('2011-09-02')).toBe('2 de set. de 2011');
  });

  it('says how many rulings "Ver mais" opens', () => {
    expect(moreRulingsLabel(2)).toBe('Ver mais 2 notas');
    expect(moreRulingsLabel(1)).toBe('Ver mais 1 nota');
  });
});

describe('format pills', () => {
  it('says banned and restricted in words, legal and not legal only to screen readers', () => {
    expect(legalityPill('banned')).toEqual({ text: ' · banida', srText: null });
    expect(legalityPill('restricted')).toEqual({ text: ' · restrita a 1 cópia', srText: null });
    expect(legalityPill('legal')).toEqual({ text: null, srText: ': legal' });
    expect(legalityPill('not_legal')).toEqual({ text: null, srText: ': não legal' });
  });
});

describe('format list (detail in three columns)', () => {
  it('marks the MTG Arena formats', () => {
    expect(FORMATS.filter((f) => f.arena).map((f) => f.key)).toEqual([
      'historic',
      'timeless',
      'alchemy',
      'brawl',
    ]);
  });

  it('says every status in words', () => {
    expect(legalityStatus('legal')).toBe('legal');
    expect(legalityStatus('not_legal')).toBe('não legal');
    expect(legalityStatus('banned')).toBe('banida');
    expect(legalityStatus('restricted')).toBe('restrita a 1 cópia');
  });

  it('counts the shown formats where the card can be played, restricted included', () => {
    expect(
      legalCount({
        commander: 'legal',
        vintage: 'restricted',
        standard: 'not_legal',
        historic: 'banned',
        oathbreaker: 'legal',
      }),
    ).toBe('Legal em 2 de 4');
    expect(legalCount({ commander: 'not_legal', vintage: 'banned' })).toBe('Não é legal em nenhum');
    expect(legalCount({ oathbreaker: 'legal' })).toBeNull();
  });
});
