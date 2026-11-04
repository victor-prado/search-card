import type { Color } from '@/types/api';

/** One mana symbol of a cost such as `{2}{W/U}{U/P}`, ready to draw. */
export interface ManaSymbol {
  /** The raw symbol without braces, e.g. `2`, `U`, `W/U`, `U/P`. */
  symbol: string;
  /** mana-font classes for the official symbol (`ms-wu`, `ms-tap`, `ms-w ms-half`), or null when it has none. */
  icon: string | null;
  /** Fallback text for symbols mana-font lacks: the symbol without slashes (`W/U` → `WU`); Phyrexian drops the `P`. */
  label: string;
  /** Colors of the symbol: one for mono symbols, two for hybrids, none for generic. */
  colors: Color[];
}

/** A mana cost split into faces: `{1}{R} // {2}{U}` → two lists (split cards and the like). */
export type ManaCostParts = ManaSymbol[][];

const COLORS: readonly string[] = ['W', 'U', 'B', 'R', 'G'];

// Scryfall's hybrid pairs, in its order ({W/U}, {U/B}… then the allied-skipping ones)
const PAIRS = ['WU', 'WB', 'UB', 'UR', 'BR', 'BG', 'RW', 'RG', 'GW', 'GU'];

/** Scryfall symbols (without braces and slashes) that mana-font draws, → its class suffix. */
const ICONS = new Map<string, string>([
  ...['W', 'U', 'B', 'R', 'G', 'C', 'X', 'Y', 'Z', 'S', 'E', 'P', 'D', 'L', 'H', 'TK', 'CHAOS'].map(
    (s): [string, string] => [s, s.toLowerCase()],
  ),
  ...[...Array(21).keys(), 100, 1000000].map((n): [string, string] => [String(n), String(n)]),
  ...PAIRS.map((p): [string, string] => [p, p.toLowerCase()]),
  ...PAIRS.map((p): [string, string] => [`${p}P`, `${p.toLowerCase()}p`]),
  ...['W', 'U', 'B', 'R', 'G'].flatMap((c): Array<[string, string]> => [
    [`2${c}`, `2${c.toLowerCase()}`],
    [`C${c}`, `c${c.toLowerCase()}`],
    [`${c}P`, `${c.toLowerCase()}p`],
  ]),
  ['T', 'tap'],
  ['Q', 'untap'],
  ['A', 'acorn'],
  ['½', '1-2'],
  ['∞', 'infinity'],
]);

/** mana-font classes for a symbol; half mana ({HW}) is the colored symbol cut in half. */
export function manaIcon(symbol: string): string | null {
  const key = symbol.replaceAll('/', '').toUpperCase();
  const half = /^H([WUBRG])$/.exec(key);
  if (half) return `ms-${half[1]!.toLowerCase()} ms-half`;
  const icon = ICONS.get(key);
  return icon ? `ms-${icon}` : null;
}

function toSymbol(symbol: string): ManaSymbol {
  const parts = symbol.split('/');
  const colors = parts.filter((p): p is Color => COLORS.includes(p));
  // Phyrexian ({U/P}) shows only its color; hybrids ({W/U}, {2/W}) show both halves
  const label = parts.filter((p) => p !== 'P').join('');
  return { symbol, icon: manaIcon(symbol), label, colors };
}

/**
 * mana-font classes for a color indicator (the dot printed on cards without a mana cost):
 * `ms-ci ms-ci-1 ms-ci-u`, split into slices for each color, in WUBRG order.
 */
export function colorIndicatorIcon(colors: readonly Color[]): string | null {
  const ordered = COLORS.filter((c) => colors.includes(c as Color));
  if (!ordered.length) return null;
  return `ms-ci ms-ci-${ordered.length} ms-ci-${ordered.join('').toLowerCase()}`;
}

/** Parses a Scryfall mana cost. Unknown text between symbols is ignored; null/empty gives `[]`. */
export function parseManaCost(cost: string | null | undefined): ManaCostParts {
  if (!cost) return [];
  return cost
    .split('//')
    .map((face) => Array.from(face.matchAll(/\{([^}]+)\}/g), (m) => toSymbol(m[1]!.toUpperCase())))
    .filter((face) => face.length > 0);
}

/** A piece of card text (Oracle, Portuguese printed text, ruling): plain text or one symbol. */
export type CardTextPart =
  | { type: 'text'; text: string }
  | ({
      type: 'symbol';
      /** Portuguese name for screen readers ("virar", "mana branca"). */ name: string;
    } & ManaSymbol);

// Scryfall's notation: {T}, {2}, {W/U}, {2/W}, {W/U/P}, {CHAOS}, {½}… — uppercase, short.
// Anything else between braces ({foo}, prose) stays text.
const SYMBOL_IN_TEXT = /\{((?:\d+|[A-Z½∞]{1,5})(?:\/(?:\d+|[A-Z]{1,2})){0,2})\}/g;

// Printed on the card without the round pip: energy, Planechase's chaos, Unfinity's ticket
const BARE_SYMBOLS = new Set(['E', 'CHAOS', 'TK']);

/** Whether a symbol is drawn in a round pip (`ms-cost`), like mana and {T}; energy and a few others are not. */
export function hasPip(symbol: string): boolean {
  return !BARE_SYMBOLS.has(symbol.toUpperCase());
}

/** Splits card text into text and `{…}` symbols; line breaks and the faces' `//` stay in the text. */
export function parseCardText(text: string | null | undefined): CardTextPart[] {
  if (!text) return [];
  const parts: CardTextPart[] = [];
  let last = 0;
  for (const m of text.matchAll(SYMBOL_IN_TEXT)) {
    if (m.index > last) parts.push({ type: 'text', text: text.slice(last, m.index) });
    const symbol = toSymbol(m[1]!);
    parts.push({ type: 'symbol', ...symbol, name: manaSymbolName(symbol.symbol) });
    last = m.index + m[0].length;
  }
  if (last < text.length) parts.push({ type: 'text', text: text.slice(last) });
  return parts;
}

const COLOR_NAMES: Record<string, string> = {
  W: 'branca',
  U: 'azul',
  B: 'preta',
  R: 'vermelha',
  G: 'verde',
  C: 'incolor',
};

const SPECIAL_NAMES: Record<string, string> = {
  T: 'virar',
  Q: 'desvirar',
  S: 'mana de neve',
  E: 'energia',
  P: 'mana phyrexiana',
  A: 'bolota',
  TK: 'tíquete',
  CHAOS: 'caos',
};

const GENERIC_NAMES: Record<string, string> = { '½': 'meio', '∞': 'infinito' };

function singleSymbolName(s: string): string {
  if (COLOR_NAMES[s]) return `mana ${COLOR_NAMES[s]}`;
  if (SPECIAL_NAMES[s]) return SPECIAL_NAMES[s];
  const half = /^H([WUBRG])$/.exec(s);
  if (half) return `meia mana ${COLOR_NAMES[half[1]!]}`;
  if (/^(\d+|[XYZ])$/.test(s)) return `${s} de mana genérica`;
  if (GENERIC_NAMES[s]) return `${GENERIC_NAMES[s]} de mana genérica`;
  return s;
}

/**
 * Portuguese name of a Scryfall symbol (without braces) for screen readers: `T` → "virar",
 * `W/U` → "mana branca ou azul", `2/W` → "2 de mana genérica ou mana branca", `U/P` → "mana
 * phyrexiana azul". A symbol it does not know is read as itself.
 */
export function manaSymbolName(symbol: string): string {
  const parts = symbol.toUpperCase().split('/');
  if (parts.length === 1) return singleSymbolName(parts[0]!);
  const phyrexian = parts.includes('P');
  const rest = parts.filter((p) => p !== 'P');
  if (rest.every((p) => COLOR_NAMES[p])) {
    return `mana${phyrexian ? ' phyrexiana' : ''} ${rest.map((p) => COLOR_NAMES[p]).join(' ou ')}`;
  }
  return rest.map(singleSymbolName).join(' ou ') + (phyrexian ? ' (phyrexiana)' : '');
}
