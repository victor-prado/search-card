import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { describe, expect, it } from 'vitest';
import {
  colorIndicatorIcon,
  hasPip,
  manaIcon,
  manaSymbolName,
  parseCardText,
  parseManaCost,
} from './mana';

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

  it('names every symbol in Portuguese', () => {
    for (const symbol of SCRYFALL) {
      if (['D', 'L', 'H'].includes(symbol)) continue; // rare; read as themselves
      expect(manaSymbolName(symbol), symbol).not.toBe(symbol);
    }
  });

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

describe('parseCardText', () => {
  const shape = (text: string) =>
    parseCardText(text).map((p) => (p.type === 'text' ? p.text : `[${p.symbol}|${p.icon}]`));

  it('splits text and symbols (Sol Ring)', () => {
    expect(parseCardText('{T}: Add {C}{C}.')).toEqual([
      { type: 'symbol', symbol: 'T', icon: 'ms-tap', label: 'T', colors: [], name: 'virar' },
      { type: 'text', text: ': Add ' },
      { type: 'symbol', symbol: 'C', icon: 'ms-c', label: 'C', colors: [], name: 'mana incolor' },
      { type: 'symbol', symbol: 'C', icon: 'ms-c', label: 'C', colors: [], name: 'mana incolor' },
      { type: 'text', text: '.' },
    ]);
  });

  it('handles hybrid, Phyrexian, energy, half and Un symbols', () => {
    expect(shape('({W/P} can be paid with either {W} or 2 life.)')).toEqual([
      '(',
      '[W/P|ms-wp]',
      ' can be paid with either ',
      '[W|ms-w]',
      ' or 2 life.)',
    ]);
    expect(shape('{2/U}{E}{E}{HW}{½}')).toEqual([
      '[2/U|ms-2u]',
      '[E|ms-e]',
      '[E|ms-e]',
      '[HW|ms-w ms-half]',
      '[½|ms-1-2]',
    ]);
  });

  it('keeps symbols mana-font lacks, without an icon', () => {
    expect(parseCardText('{W/U/R}')).toEqual([
      {
        type: 'symbol',
        symbol: 'W/U/R',
        icon: null,
        label: 'WUR',
        colors: ['W', 'U', 'R'],
        name: 'mana branca ou azul ou vermelha',
      },
    ]);
  });

  it('leaves text without symbols, and braces around anything else, as text', () => {
    expect(shape('Flying')).toEqual(['Flying']);
    expect(shape('Name a {foo} or {}.')).toEqual(['Name a {foo} or {}.']);
    expect(parseCardText('')).toEqual([]);
    expect(parseCardText(null)).toEqual([]);
  });

  it('keeps line breaks and the faces separator in the text', () => {
    expect(shape('{T}: Add {G}.\n//\nFlying\nVigilance')).toEqual([
      '[T|ms-tap]',
      ': Add ',
      '[G|ms-g]',
      '.\n//\nFlying\nVigilance',
    ]);
  });
});

describe('hasPip', () => {
  it('draws mana and tap in a pip, energy and chaos bare', () => {
    expect(['W', '2', 'W/U', 'T', 'Q', 'C'].every(hasPip)).toBe(true);
    expect(['E', 'CHAOS', 'TK'].some(hasPip)).toBe(false);
  });
});

describe('manaSymbolName', () => {
  it('reads symbols in Portuguese', () => {
    expect(manaSymbolName('T')).toBe('virar');
    expect(manaSymbolName('Q')).toBe('desvirar');
    expect(manaSymbolName('R')).toBe('mana vermelha');
    expect(manaSymbolName('2')).toBe('2 de mana genérica');
    expect(manaSymbolName('X')).toBe('X de mana genérica');
    expect(manaSymbolName('W/U')).toBe('mana branca ou azul');
    expect(manaSymbolName('2/W')).toBe('2 de mana genérica ou mana branca');
    expect(manaSymbolName('U/P')).toBe('mana phyrexiana azul');
    expect(manaSymbolName('G/U/P')).toBe('mana phyrexiana verde ou azul');
    expect(manaSymbolName('C/W')).toBe('mana incolor ou branca');
    expect(manaSymbolName('HR')).toBe('meia mana vermelha');
    expect(manaSymbolName('½')).toBe('meio de mana genérica');
    expect(manaSymbolName('PW')).toBe('PW');
  });
});
