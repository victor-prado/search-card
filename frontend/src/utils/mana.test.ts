import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { describe, expect, it } from 'vitest';
import { colorIndicatorIcon, manaIcon, parseManaCost } from './mana';

describe('parseManaCost', () => {
  it('splits symbols and colors them', () => {
    expect(parseManaCost('{3}{U}{U}')).toEqual([
      [
        { symbol: '3', icon: 'ms-3', label: '3', colors: [] },
        { symbol: 'U', icon: 'ms-u', label: 'U', colors: ['U'] },
        { symbol: 'U', icon: 'ms-u', label: 'U', colors: ['U'] },
      ],
    ]);
  });

  it('handles hybrid, Phyrexian and generic hybrid symbols', () => {
    expect(parseManaCost('{W/U}{U/P}{2/G}{X}')[0]).toEqual([
      { symbol: 'W/U', icon: 'ms-wu', label: 'WU', colors: ['W', 'U'] },
      { symbol: 'U/P', icon: 'ms-up', label: 'U', colors: ['U'] },
      { symbol: '2/G', icon: 'ms-2g', label: '2G', colors: ['G'] },
      { symbol: 'X', icon: 'ms-x', label: 'X', colors: [] },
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

describe('manaIcon', () => {
  it('maps Scryfall symbols to mana-font classes', () => {
    expect(manaIcon('G/U')).toBe('ms-gu');
    expect(manaIcon('B/G/P')).toBe('ms-bgp');
    expect(manaIcon('C/W')).toBe('ms-cw');
    expect(manaIcon('T')).toBe('ms-tap');
    expect(manaIcon('Q')).toBe('ms-untap');
    expect(manaIcon('½')).toBe('ms-1-2');
    expect(manaIcon('∞')).toBe('ms-infinity');
    expect(manaIcon('HR')).toBe('ms-r ms-half');
    expect(manaIcon('1000000')).toBe('ms-1000000');
    expect(manaIcon('W/U/R')).toBeNull();
  });

  // Every symbol in Scryfall's /symbology that can appear in a mana cost
  const SCRYFALL = [
    ...'W U B R G C X Y Z S E P D L H T Q A TK CHAOS ½ ∞ 100 1000000 HW HR'.split(' '),
    ...Array.from({ length: 21 }, (_, n) => String(n)),
    ...'W/U W/B U/B U/R B/R B/G R/W R/G G/W G/U'.split(' '),
    ...'W/U/P W/B/P U/B/P U/R/P B/R/P B/G/P R/W/P R/G/P G/W/P G/U/P'.split(' '),
    ...'2/W 2/U 2/B 2/R 2/G C/W C/U C/B C/R C/G W/P U/P B/P R/P G/P'.split(' '),
  ];

  it('only uses classes that exist in mana-font', () => {
    const require = createRequire(import.meta.url);
    const css = readFileSync(require.resolve('mana-font/css/mana.css'), 'utf8');
    const classes = new Set(Array.from(css.matchAll(/\.(ms-[a-z0-9-]+)/g), (m) => m[1]));
    for (const symbol of SCRYFALL) {
      const icon = manaIcon(symbol);
      expect(icon, symbol).not.toBeNull();
      for (const c of icon!.split(' ')) expect(classes, `${symbol} → ${c}`).toContain(c);
    }
  });
});

describe('colorIndicatorIcon', () => {
  it('slices the dot per color, in WUBRG order', () => {
    expect(colorIndicatorIcon(['U'])).toBe('ms-ci ms-ci-1 ms-ci-u');
    expect(colorIndicatorIcon(['G', 'W'])).toBe('ms-ci ms-ci-2 ms-ci-wg');
    expect(colorIndicatorIcon([])).toBeNull();
  });
});
