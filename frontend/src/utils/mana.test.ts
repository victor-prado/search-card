import { describe, expect, it } from 'vitest';
import { parseManaCost } from './mana';

describe('parseManaCost', () => {
  it('splits symbols and colors them', () => {
    expect(parseManaCost('{3}{U}{U}')).toEqual([
      [
        { symbol: '3', label: '3', colors: [] },
        { symbol: 'U', label: 'U', colors: ['U'] },
        { symbol: 'U', label: 'U', colors: ['U'] },
      ],
    ]);
  });

  it('handles hybrid, Phyrexian and generic hybrid symbols', () => {
    expect(parseManaCost('{W/U}{U/P}{2/G}{X}')[0]).toEqual([
      { symbol: 'W/U', label: 'WU', colors: ['W', 'U'] },
      { symbol: 'U/P', label: 'U', colors: ['U'] },
      { symbol: '2/G', label: '2G', colors: ['G'] },
      { symbol: 'X', label: 'X', colors: [] },
    ]);
  });

  it('splits faces and ignores empty costs', () => {
    expect(parseManaCost('{1}{R} // {2}{U}').map((f) => f.map((s) => s.symbol))).toEqual([
      ['1', 'R'],
      ['2', 'U'],
    ]);
    expect(parseManaCost('')).toEqual([]);
    expect(parseManaCost(null)).toEqual([]);
    expect(parseManaCost(' // {G}')).toHaveLength(1);
  });
});
