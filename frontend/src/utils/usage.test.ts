import { describe, expect, it } from 'vitest';
import { checkVisit, localDay, weekStart } from './usage';
import { USAGE_EVENTS } from './usage-events';

// Wednesday, 2026-10-21; its week starts on Monday the 19th, last week on the 12th
const WED = new Date(2026, 9, 21, 15, 30);

describe('weekStart', () => {
  it('is the Monday of the week, Sunday included in the week before it', () => {
    expect(localDay(weekStart(WED))).toBe('2026-10-19');
    expect(localDay(weekStart(new Date(2026, 9, 19, 0, 5)))).toBe('2026-10-19');
    expect(localDay(weekStart(new Date(2026, 9, 25, 23, 59)))).toBe('2026-10-19');
    expect(localDay(weekStart(new Date(2026, 10, 1)))).toBe('2026-10-26'); // across a month
  });
});

describe('checkVisit', () => {
  it('a browser that never came: first ever, first this week', () => {
    expect(checkVisit(null, WED)).toEqual({
      flags: { firstThisWeek: true, visitedLastWeek: false, firstEver: true },
      days: ['2026-10-21'],
    });
  });

  it('came last week, not yet this week: returning', () => {
    expect(checkVisit(['2026-10-14', '2026-10-05'], WED).flags).toEqual({
      firstThisWeek: true,
      visitedLastWeek: true,
      firstEver: false,
    });
  });

  it('already came this week (Monday): not the first this week', () => {
    expect(checkVisit(['2026-10-19', '2026-10-13'], WED).flags).toEqual({
      firstThisWeek: false,
      visitedLastWeek: true,
      firstEver: false,
    });
  });

  it('came long ago only: neither last week nor first ever', () => {
    expect(checkVisit(['2026-10-01'], WED).flags).toEqual({
      firstThisWeek: true,
      visitedLastWeek: false,
      firstEver: false,
    });
  });

  it('already reported today: nothing to send', () => {
    expect(checkVisit(['2026-10-21', '2026-10-14'], WED)).toEqual({
      flags: null,
      days: ['2026-10-21', '2026-10-14'],
    });
  });

  it('keeps three weeks of days and ignores what it cannot read', () => {
    const many = Array.from({ length: 30 }, (_, i) => localDay(new Date(2026, 8, 1 + i)));
    const { days } = checkVisit([...many, 42, 'ontem', null], WED);
    expect(days).toHaveLength(21);
    expect(days[0]).toBe('2026-10-21');
    expect(checkVisit('not a list', WED).flags?.firstEver).toBe(true);
  });
});

describe('USAGE_EVENTS', () => {
  it('names and values stay short, as the backend stores them', () => {
    for (const [name, props] of Object.entries(USAGE_EVENTS)) {
      expect(name.length).toBeLessThanOrEqual(40);
      const all = Object.entries(props).flatMap(([p, values]) =>
        (values as readonly string[]).map((v) => `${p}=${v}`),
      );
      expect(all.join(';').length).toBeLessThanOrEqual(200);
    }
  });
});
