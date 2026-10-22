import type { PricePoint } from '@/types/api';
import { type Currency, priceIn } from '@/utils/format';

/**
 * Geometry of the price trend chart (one series, one y-axis), in pixels of the drawing area. Kept
 * free of Vue and the DOM so it can be tested; the component only measures its width and draws.
 */

export interface ChartBox {
  width: number;
  height: number;
  /** Space for the y tick labels on the left, and so on. */
  padding: { top: number; right: number; bottom: number; left: number };
}

export interface PlottedPoint {
  date: string;
  price: number;
  x: number;
  y: number;
}

export interface ChartLayout {
  /** Every priced point, oldest first. */
  points: PlottedPoint[];
  /** SVG `points` strings; a day without a price breaks the line. */
  segments: string[];
  /** Clean y values (e.g. 0,2 / 0,3 / 0,4) with their pixel row. */
  yTicks: Array<{ value: number; y: number }>;
}

const DAY = 86_400_000;

/** `YYYY-MM-DD` (UTC, as the API sends it) → epoch millis. */
export function dayOf(date: string): number {
  const [y = 0, m = 1, d = 1] = date.split('-').map(Number);
  return Date.UTC(y, m - 1, d);
}

/** Today's date in UTC, the API's clock for price snapshots. */
export function todayUtc(now = new Date()): string {
  return now.toISOString().slice(0, 10);
}

/** A 1 / 2 / 2.5 / 5 × 10ⁿ step that splits the range into about `count - 1` parts. */
function niceStep(range: number, count: number): number {
  const raw = range / Math.max(1, count - 1);
  const magnitude = 10 ** Math.floor(Math.log10(raw));
  const step = [1, 2, 2.5, 5, 10].find((s) => s * magnitude >= raw) ?? 10;
  return step * magnitude;
}

/** About `count` round tick values covering [min, max]; a flat series gets a band around it. */
export function niceTicks(min: number, max: number, count = 3): number[] {
  if (max - min < 1e-9) {
    const pad = Math.max(Math.abs(max) * 0.1, 0.01);
    min -= pad;
    max += pad;
  }
  const step = niceStep(max - min, count);
  const start = Math.max(0, Math.floor(min / step) * step);
  const end = Math.ceil(max / step) * step;
  const ticks: number[] = [];
  for (let v = start; v <= end + step / 2; v += step) ticks.push(Number(v.toFixed(10)));
  return ticks;
}

/**
 * Places the series on a time axis spanning the whole period — `days` days ending `today` — so a
 * history shorter than the period starts mid-chart instead of being stretched.
 */
export function layoutChart(
  data: PricePoint[],
  box: ChartBox,
  days: number,
  today: string,
  currency: Currency = 'USD',
): ChartLayout {
  const { width, height, padding: p } = box;
  const end = dayOf(today);
  const start = end - (days - 1) * DAY;
  const plotW = Math.max(1, width - p.left - p.right);
  const plotH = Math.max(1, height - p.top - p.bottom);

  const values = data.map((d) => ({ date: d.date, price: priceIn(d, currency) }));
  const priced = values.filter((d): d is { date: string; price: number } => d.price != null);
  if (priced.length === 0) return { points: [], segments: [], yTicks: [] };

  const prices = priced.map((d) => d.price);
  const ticks = niceTicks(Math.min(...prices), Math.max(...prices));
  const lo = ticks[0]!;
  const hi = ticks[ticks.length - 1]!;

  const x = (date: string) =>
    p.left + (days <= 1 ? plotW : ((dayOf(date) - start) / (end - start)) * plotW);
  const y = (v: number) => p.top + plotH - ((v - lo) / (hi - lo)) * plotH;

  const points = priced.map((d) => ({ date: d.date, price: d.price, x: x(d.date), y: y(d.price) }));

  // Consecutive priced days form a segment; a gap in the data (a null day) starts a new one
  const segments: string[] = [];
  let current: string[] = [];
  values.forEach((d) => {
    if (d.price == null) {
      if (current.length) segments.push(current.join(' '));
      current = [];
    } else {
      current.push(`${round(x(d.date))},${round(y(d.price))}`);
    }
  });
  if (current.length) segments.push(current.join(' '));

  return { points, segments, yTicks: ticks.map((value) => ({ value, y: y(value) })) };
}

/** The point whose x is closest to `px` (the crosshair snaps to it). */
export function nearestPoint(points: PlottedPoint[], px: number): number {
  let best = -1;
  let bestDist = Infinity;
  points.forEach((pt, i) => {
    const dist = Math.abs(pt.x - px);
    if (dist < bestDist) {
      best = i;
      bestDist = dist;
    }
  });
  return best;
}

/** Change from the first to the last priced point, as a fraction (0.12 = +12 %); null if < 2 points. */
export function priceChange(data: PricePoint[], currency: Currency = 'USD'): number | null {
  const priced = data.map((d) => priceIn(d, currency)).filter((p) => p != null);
  const first = priced[0];
  const last = priced[priced.length - 1];
  if (priced.length < 2 || first == null || last == null || first === 0) return null;
  return (last - first) / first;
}

const round = (n: number) => Math.round(n * 10) / 10;
