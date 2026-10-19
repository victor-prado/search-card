import { describe, expect, it } from 'vitest';
import { FORMATS, findIgnoringAccents, foldText, translatedName } from './format';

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
