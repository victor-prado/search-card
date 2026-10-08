import type { Color } from '@/types/api';

/** One mana symbol of a cost such as `{2}{W/U}{U/P}`, ready to draw as a colored pip. */
export interface ManaSymbol {
  /** The raw symbol without braces, e.g. `2`, `U`, `W/U`, `U/P`. */
  symbol: string;
  /** What the pip shows: the symbol without slashes (`W/U` → `WU`); Phyrexian drops the `P`. */
  label: string;
  /** Colors the pip is painted with: one for mono symbols, two for hybrids, none for generic. */
  colors: Color[];
}

/** A mana cost split into faces: `{1}{R} // {2}{U}` → two lists (split cards and the like). */
export type ManaCostParts = ManaSymbol[][];

const COLORS: readonly string[] = ['W', 'U', 'B', 'R', 'G'];

function toSymbol(symbol: string): ManaSymbol {
  const parts = symbol.split('/');
  const colors = parts.filter((p): p is Color => COLORS.includes(p));
  // Phyrexian ({U/P}) shows only its color; hybrids ({W/U}, {2/W}) show both halves
  const label = parts.filter((p) => p !== 'P').join('');
  return { symbol, label, colors };
}

/** Parses a Scryfall mana cost. Unknown text between symbols is ignored; null/empty gives `[]`. */
export function parseManaCost(cost: string | null | undefined): ManaCostParts {
  if (!cost) return [];
  return cost
    .split('//')
    .map((face) => Array.from(face.matchAll(/\{([^}]+)\}/g), (m) => toSymbol(m[1]!.toUpperCase())))
    .filter((face) => face.length > 0);
}
