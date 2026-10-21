/**
 * Visits, remembered by the browser only (proposal 003): this browser keeps the days it opened the app
 * and, once a day, tells the backend three yes/no answers worked out from them. The dates never leave
 * the device, and nothing identifies it.
 */

/** Days kept: enough to know about last week. */
const KEEP_DAYS = 21;

export interface VisitFlags {
  firstThisWeek: boolean;
  visitedLastWeek: boolean;
  firstEver: boolean;
}

export interface VisitCheck {
  /** null when today's visit was already reported. */
  flags: VisitFlags | null;
  /** The days to keep, today included, most recent first. */
  days: string[];
}

/** `YYYY-MM-DD` of [date] in the browser's time zone. */
export function localDay(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** The Monday of [date]'s week (ISO weeks), at local midnight. */
export function weekStart(date: Date): Date {
  const start = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  start.setDate(start.getDate() - ((start.getDay() + 6) % 7));
  return start;
}

/**
 * What to report for a visit on [now], given the days this browser visited before ([stored], as kept by
 * the last call; anything unreadable is ignored).
 */
export function checkVisit(stored: unknown, now: Date): VisitCheck {
  const today = localDay(now);
  const before = Array.isArray(stored)
    ? stored.filter((d): d is string => typeof d === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(d))
    : [];
  const days = [today, ...before.filter((d) => d !== today)].sort().reverse().slice(0, KEEP_DAYS);
  if (before.includes(today)) return { flags: null, days };

  const thisWeek = localDay(weekStart(now));
  const lastWeekDate = weekStart(now);
  lastWeekDate.setDate(lastWeekDate.getDate() - 7);
  const lastWeek = localDay(lastWeekDate);
  return {
    flags: {
      firstThisWeek: !before.some((d) => d >= thisWeek),
      visitedLastWeek: before.some((d) => d >= lastWeek && d < thisWeek),
      firstEver: before.length === 0,
    },
    days,
  };
}
